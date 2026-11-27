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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.conectacidadao.R
import com.example.conectacidadao.ui.theme.ConectaCidadaoTheme

/** Verde de sucesso para o estado "permissão concedida". */
private val SuccessGreen = Color(0xFF2ECC71)

/** Altura mínima recomendada para alvos de toque acessíveis (Req 2, alvos ≥ 48 dp). */
private val MinTouchTarget = 56.dp

/**
 * Onboarding_Permissao — segunda etapa do fluxo, exibida APÓS a Tela_Transparencia e
 * ANTES da Chat_Screen (TRANSPARENCIA -> ONBOARDING -> CONTEUDO).
 *
 * Explica, no tom do Neto_Virtual, a finalidade das duas permissões necessárias
 * (Serviço de Acessibilidade e sobreposição de tela) e oferece botões para abrir a
 * configuração do sistema de cada uma. Cada cartão mostra um estado visual claro:
 * ícone verde de "ativado" quando a permissão está concedida (Req 2.4, 2.5) ou estado
 * pendente quando ainda falta, indicando claramente o que resta (Req 2.6).
 *
 * O botão "Começar a usar" só fica habilitado quando AMBAS as permissões estão
 * concedidas (Req 2.7). A re-checagem no ON_RESUME e o gating fino do step inicial
 * são responsabilidade da tarefa 4.2 — aqui os estados chegam prontos via parâmetros.
 *
 * Requisitos: 2.1, 2.2, 2.3, 2.4, 2.5, 2.6
 *
 * @param hasAccessibilityPermission true se o Serviço de Acessibilidade já está ativo.
 * @param hasOverlayPermission true se a permissão de sobreposição de tela já foi concedida.
 * @param onOpenAccessibilitySettings abre `ACTION_ACCESSIBILITY_SETTINGS`.
 * @param onOpenOverlaySettings abre `ACTION_MANAGE_OVERLAY_PERMISSION`.
 * @param onContinue acionado ao tocar em "Começar a usar" (habilitado só com ambas concedidas).
 * @param modifier modifier opcional para a raiz da tela.
 */
@Composable
fun OnboardingScreen(
    hasAccessibilityPermission: Boolean,
    hasOverlayPermission: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val allGranted = hasAccessibilityPermission && hasOverlayPermission

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        // Título grande e acolhedor
        Text(
            text = stringResource(R.string.onboarding_title),
            fontSize = 26.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.onboarding_subtitle),
            fontSize = 18.sp,
            lineHeight = 26.sp,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(Modifier.height(20.dp))

        // Cartão 1 — Serviço de Acessibilidade (Req 2.1, 2.3, 2.4, 2.6)
        PermissionCard(
            title = stringResource(R.string.onboarding_accessibility_title),
            description = stringResource(R.string.onboarding_accessibility_desc),
            buttonLabel = stringResource(R.string.onboarding_accessibility_button),
            successLabel = stringResource(R.string.onboarding_accessibility_success),
            pendingLabel = stringResource(R.string.onboarding_accessibility_pending),
            granted = hasAccessibilityPermission,
            onOpenSettings = onOpenAccessibilitySettings
        )

        Spacer(Modifier.height(16.dp))

        // Cartão 2 — Sobreposição de tela (Req 2.2, 2.3, 2.5, 2.6)
        PermissionCard(
            title = stringResource(R.string.onboarding_overlay_title),
            description = stringResource(R.string.onboarding_overlay_desc),
            buttonLabel = stringResource(R.string.onboarding_overlay_button),
            successLabel = stringResource(R.string.onboarding_overlay_success),
            pendingLabel = stringResource(R.string.onboarding_overlay_pending),
            granted = hasOverlayPermission,
            onOpenSettings = onOpenOverlaySettings
        )

        Spacer(Modifier.height(20.dp))

        // Resumo do que ainda falta / tudo pronto (Req 2.6)
        StatusSummary(
            hasAccessibilityPermission = hasAccessibilityPermission,
            hasOverlayPermission = hasOverlayPermission
        )

        Spacer(Modifier.height(20.dp))

        // Botão "Começar a usar" — habilitado só quando AMBAS concedidas (Req 2.7)
        Button(
            onClick = onContinue,
            enabled = allGranted,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTouchTarget),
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
                text = stringResource(R.string.onboarding_continue_button),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(8.dp))
    }
}

/**
 * Cartão de uma permissão: título, explicação simples da finalidade, botão para abrir
 * a configuração do sistema (altura ≥ 48 dp) e um estado visual claro de sucesso
 * (ícone verde + "Ativado") ou pendente.
 */
@Composable
private fun PermissionCard(
    title: String,
    description: String,
    buttonLabel: String,
    successLabel: String,
    pendingLabel: String,
    granted: Boolean,
    onOpenSettings: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (granted) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (granted) SuccessGreen else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Título do cartão com indicador de estado
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Info,
                    contentDescription = null,
                    tint = if (granted) SuccessGreen else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(Modifier.height(10.dp))

            // Explicação simples da finalidade (Req 2.1 / 2.2)
            Text(
                text = description,
                fontSize = 17.sp,
                lineHeight = 25.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(14.dp))

            // Estado visual claro: sucesso (verde) ou pendente
            PermissionStatusRow(
                granted = granted,
                successLabel = successLabel,
                pendingLabel = pendingLabel
            )

            Spacer(Modifier.height(12.dp))

            // Botão que abre a configuração do sistema (Req 2.3), alvo de toque ≥ 48 dp
            Button(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (granted) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Info,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = buttonLabel,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/** Linha de estado da permissão: verde "Ativado" quando concedida, ou pendente. */
@Composable
private fun PermissionStatusRow(
    granted: Boolean,
    successLabel: String,
    pendingLabel: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Info,
            contentDescription = null,
            tint = if (granted) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (granted) successLabel else pendingLabel,
            fontSize = 16.sp,
            fontWeight = if (granted) FontWeight.Bold else FontWeight.Medium,
            color = if (granted) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Resumo que indica claramente o que ainda falta (Req 2.6) ou que está tudo pronto.
 * - Nenhuma concedida -> "faltam os dois passinhos".
 * - Exatamente uma faltando -> "falta só mais um".
 * - Ambas concedidas -> mensagem de tudo pronto.
 */
@Composable
private fun StatusSummary(
    hasAccessibilityPermission: Boolean,
    hasOverlayPermission: Boolean
) {
    val grantedCount =
        (if (hasAccessibilityPermission) 1 else 0) + (if (hasOverlayPermission) 1 else 0)
    val allGranted = grantedCount == 2

    val summaryText = when (grantedCount) {
        2 -> stringResource(R.string.onboarding_all_set_desc)
        1 -> stringResource(R.string.onboarding_missing_one)
        else -> stringResource(R.string.onboarding_missing_both)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (allGranted) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (allGranted) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.onboarding_all_set_title),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            Text(
                text = summaryText,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                textAlign = TextAlign.Start,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 1000, name = "Onboarding — nada concedido")
@Composable
private fun OnboardingScreenNonePreview() {
    ConectaCidadaoTheme {
        Surface {
            Box(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                OnboardingScreen(
                    hasAccessibilityPermission = false,
                    hasOverlayPermission = false,
                    onOpenAccessibilitySettings = {},
                    onOpenOverlaySettings = {},
                    onContinue = {}
                )
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 1000, name = "Onboarding — só acessibilidade")
@Composable
private fun OnboardingScreenPartialPreview() {
    ConectaCidadaoTheme {
        Surface {
            Box(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                OnboardingScreen(
                    hasAccessibilityPermission = true,
                    hasOverlayPermission = false,
                    onOpenAccessibilitySettings = {},
                    onOpenOverlaySettings = {},
                    onContinue = {}
                )
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 1000, name = "Onboarding — tudo pronto")
@Composable
private fun OnboardingScreenAllGrantedPreview() {
    ConectaCidadaoTheme {
        Surface {
            Box(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                OnboardingScreen(
                    hasAccessibilityPermission = true,
                    hasOverlayPermission = true,
                    onOpenAccessibilitySettings = {},
                    onOpenOverlaySettings = {},
                    onContinue = {}
                )
            }
        }
    }
}
