import { createClient } from "npm:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
};
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), {
  status, headers: { ...cors, "Content-Type": "application/json" },
});

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  const url = new URL(req.url);
  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const secretKeys = JSON.parse(Deno.env.get("SUPABASE_SECRET_KEYS") ?? "{}");
  const publishableKeys = JSON.parse(Deno.env.get("SUPABASE_PUBLISHABLE_KEYS") ?? "{}");
  const adminKey = secretKeys.default;
  if (!supabaseUrl || !adminKey) return json({ error: "Backend is not configured." }, 500);
  const admin = createClient(supabaseUrl, adminKey, { auth: { persistSession: false } });

  try {
    if (url.searchParams.get("action") === "cleanup") {
      if (req.headers.get("apikey") !== publishableKeys.default) return json({ error: "Unauthorized" }, 401);
      const { data: expired, error } = await admin.from("sigi_images")
        .select("id, object_path").lte("expires_at", new Date().toISOString()).limit(500);
      if (error) throw error;
      if (expired?.length) {
        const paths = expired.map((x) => x.object_path);
        const removed = await admin.storage.from("sigi-images").remove(paths);
        if (removed.error) throw removed.error;
        const ids = expired.map((x) => x.id);
        const deleted = await admin.from("sigi_images").delete().in("id", ids);
        if (deleted.error) throw deleted.error;
      }
      return json({ deleted: expired?.length ?? 0 });
    }

    if (req.method === "GET") {
      // Accept the new short path /sigi-share/{code} and keep old ?token= links working.
      const pathCode = url.pathname.split("/").filter(Boolean).at(-1);
      const token = url.searchParams.get("token") ?? (pathCode !== "sigi-share" ? pathCode : null);
      if (!token) return new Response("Missing image link token.", { status: 400, headers: cors });
      const { data: item, error } = await admin.from("sigi_images")
        .select("object_path, expires_at").eq("share_token", token)
        .gt("expires_at", new Date().toISOString()).maybeSingle();
      if (error) throw error;
      if (!item) return new Response("This image link has expired or does not exist.", {
        status: 404, headers: { ...cors, "Content-Type": "text/plain; charset=utf-8" },
      });
      const { data: signed, error: signError } = await admin.storage.from("sigi-images")
        .createSignedUrl(item.object_path, 60);
      if (signError) throw signError;
      return Response.redirect(signed.signedUrl, 302);
    }

    if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);
    const form = await req.formData();
    const file = form.get("image");
    if (!(file instanceof File)) return json({ error: "Send an image in the 'image' field." }, 400);
    const allowed = new Set(["image/jpeg", "image/png", "image/webp", "image/gif"]);
    if (!allowed.has(file.type)) return json({ error: "Unsupported image type." }, 415);
    if (file.size < 1 || file.size > 20 * 1024 * 1024) return json({ error: "Image must be between 1 byte and 20 MB." }, 413);
    const ext = ({ "image/jpeg": "jpg", "image/png": "png", "image/webp": "webp", "image/gif": "gif" } as Record<string, string>)[file.type];
    const objectPath = `${crypto.randomUUID()}.${ext}`;
    // 9 random bytes become a 12-character URL-safe code (about 72 bits of entropy).
    const random = crypto.getRandomValues(new Uint8Array(9));
    const token = btoa(String.fromCharCode(...random)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
    const uploaded = await admin.storage.from("sigi-images").upload(objectPath, file, { contentType: file.type, upsert: false });
    if (uploaded.error) throw uploaded.error;
    const inserted = await admin.from("sigi_images").insert({ object_path: objectPath, content_type: file.type, share_token: token });
    if (inserted.error) {
      await admin.storage.from("sigi-images").remove([objectPath]);
      throw inserted.error;
    }
    return json({ share_url: `${supabaseUrl}/functions/v1/sigi-share/${token}`, expires_in_days: 30 }, 201);
  } catch (error) {
    console.error("SIGI request failed:", error);
    return json({ error: "Unable to process image request." }, 500);
  }
});