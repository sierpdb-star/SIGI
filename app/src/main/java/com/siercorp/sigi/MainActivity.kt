package com.siercorp.sigi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SigiHome() }
    }
}

@Composable
private fun SigiHome() {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("SIGI", style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(8.dp))
                Text("Suas imagens, prontas para compartilhar.")
                Spacer(Modifier.height(28.dp))
                Button(
                    onClick = { /* Seletor de imagens será conectado na próxima etapa. */ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Selecionar imagem")
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { /* Fluxo de conta opcional será implementado depois. */ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Criar login (opcional)")
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    "Os links públicos e o armazenamento na nuvem serão ativados após a integração do serviço de backend."
                )
            }
        }
    }
}
