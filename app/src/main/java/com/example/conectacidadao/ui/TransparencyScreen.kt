package com.example.conectacidadao.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.conectacidadao.R
import com.example.conectacidadao.ui.theme.ConectaCidadaoTheme

/**
 * Tela_Transparencia — exibida no primeiro acesso, ANTES de qualquer permissão.
 *
 * Explica, em linguagem simples e no tom do Neto_Virtual, que o serviço lê apenas
 * rótulos/textos da tela e deixa explícito o que o app NÃO faz (não lê senha, CPF
 * digitado, dados bancários, não armazena dados, não pede a senha do Gov.br).
 *
 * O wiring de navegação (gating do consentimento) é responsabilidade da tarefa 3.2.
 * Aqui apenas recebemos [onConsent] e o chamamos no clique do botão de consentimento.
 *
 * Requisitos: 1.1, 1.2, 1.3, 1.4, 1.5
 *
 * @param onConsent callback acionado quando o cidadão confirma o consentimento.
 * @param modifier modifier opcional para a raiz da tela.
 */
@Composable
fun TransparencyScreen(
    onConsent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        // Título grande e acolhedor
        Text(
            text = stringResource(R.string.transparency_title),
            fontSize = 26.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(12.dp))

        // Introdução em linguagem simples
        Text(
            text = stringResource(R.string.transparency_intro),
            fontSize = 18.sp,
            lineHeight = 26.sp,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(Modifier.height(20.dp))

        // Bloco: "O que eu leio na tela" (ícone de escudo/check, tom positivo)
        PositiveCard()

        Spacer(Modifier.height(16.dp))

        // Bloco: "O que eu nunca faço" (lista de itens que o app NÃO faz)
        NegativeCard()

        Spacer(Modifier.height(16.dp))

        // Reforço tranquilizador: o cidadão está no comando
        Text(
            text = stringResource(R.string.transparency_reassurance),
            fontSize = 16.sp,
            lineHeight = 24.sp,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(24.dp))

        // Botão de consentimento grande, largura preenchida, altura >= 48dp
        Button(
            onClick = onConsent,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.transparency_consent_button),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(8.dp))
    }
}

/** Bloco positivo: o que o serviço LÊ na tela. */
@Composable
private fun PositiveCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.transparency_reads_title),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(24.dp)
                        .padding(top = 2.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.transparency_reads_item),
                    fontSize = 17.sp,
                    lineHeight = 25.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

/** Bloco negativo: o que o serviço NUNCA faz (senha, CPF, banco, armazenamento, Gov.br). */
@Composable
private fun NegativeCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.transparency_not_title),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))

            NeverItem(text = stringResource(R.string.transparency_not_password))
            NeverItem(text = stringResource(R.string.transparency_not_cpf))
            NeverItem(text = stringResource(R.string.transparency_not_bank))
            NeverItem(text = stringResource(R.string.transparency_not_store))
            NeverItem(
                text = stringResource(R.string.transparency_not_govbr_password),
                isLast = true
            )
        }
    }
}

/** Um item da lista "O que eu nunca faço", com ícone de bloqueio. */
@Composable
private fun NeverItem(
    text: String,
    isLast: Boolean = false,
    icon: ImageVector = Icons.Default.Lock
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier
                .size(24.dp)
                .padding(top = 2.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            fontSize = 17.sp,
            lineHeight = 25.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (!isLast) {
        Spacer(Modifier.height(10.dp))
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun TransparencyScreenPreview() {
    ConectaCidadaoTheme {
        Surface {
            Box(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                TransparencyScreen(onConsent = {})
            }
        }
    }
}
