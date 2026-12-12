# SIGI — SIER CORP

Aplicativo Android para armazenar e compartilhar imagens por links públicos, com expiração automática após 30 dias.

## Regras do produto
- O app abre sem exigir cadastro.
- Uso local disponível sem conta; cadastro é opcional e fica acessível em “Criar login”.
- Ao entrar/criar conta, a biblioteca local deverá ser vinculada à conta e sincronizada sem apagar o histórico.
- Imagens compartilhadas geram um link que abre no navegador, sem exigir instalação do SIGI.
- Cada compartilhamento expira automaticamente após 30 dias.
- O proprietário deve poder excluir uma imagem antes do vencimento.
- Compartilhamentos anônimos precisam de um token de gerenciamento seguro para permitir exclusão sem conta.

## Etapas
1. Estrutura Android e interface inicial.
2. Seleção de imagens, pré-visualização e histórico local.
3. Backend de armazenamento, banco de dados, links públicos e exclusão agendada.
4. Cadastro opcional e sincronização entre dispositivos.
5. Segurança, testes e publicação.

## Estado atual
Etapa 1 em construção. Upload na nuvem, links públicos e expiração ainda dependem da configuração do backend; não são considerados prontos nesta etapa.
