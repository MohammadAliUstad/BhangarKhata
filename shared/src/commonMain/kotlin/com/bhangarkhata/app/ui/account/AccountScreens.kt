package com.bhangarkhata.app.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.app_name
import bhangarkhata.shared.generated.resources.auth_change_number
import bhangarkhata.shared.generated.resources.auth_code
import bhangarkhata.shared.generated.resources.auth_code_sent
import bhangarkhata.shared.generated.resources.auth_google
import bhangarkhata.shared.generated.resources.auth_or
import bhangarkhata.shared.generated.resources.auth_phone
import bhangarkhata.shared.generated.resources.auth_problem_bad_code
import bhangarkhata.shared.generated.resources.auth_problem_bad_number
import bhangarkhata.shared.generated.resources.auth_problem_not_set_up
import bhangarkhata.shared.generated.resources.auth_problem_offline
import bhangarkhata.shared.generated.resources.auth_problem_other
import bhangarkhata.shared.generated.resources.auth_problem_too_many
import bhangarkhata.shared.generated.resources.auth_resend
import bhangarkhata.shared.generated.resources.auth_send_code
import bhangarkhata.shared.generated.resources.auth_tagline
import bhangarkhata.shared.generated.resources.auth_verify
import bhangarkhata.shared.generated.resources.biz_check_again
import bhangarkhata.shared.generated.resources.biz_create
import bhangarkhata.shared.generated.resources.biz_create_hint
import bhangarkhata.shared.generated.resources.biz_failed
import bhangarkhata.shared.generated.resources.biz_invited
import bhangarkhata.shared.generated.resources.biz_join
import bhangarkhata.shared.generated.resources.biz_join_hint
import bhangarkhata.shared.generated.resources.biz_name
import bhangarkhata.shared.generated.resources.biz_signed_in_as
import bhangarkhata.shared.generated.resources.biz_title
import bhangarkhata.shared.generated.resources.family_sign_out
import com.bhangarkhata.app.account.AuthProblem
import com.bhangarkhata.app.ui.components.ButtonShape
import com.bhangarkhata.app.ui.components.DoubleRule
import com.bhangarkhata.app.ui.components.IconBadge
import com.bhangarkhata.app.ui.components.SectionCard
import com.bhangarkhata.app.ui.components.TextInput
import com.bhangarkhata.app.ui.theme.BrandColors
import com.bhangarkhata.app.ui.theme.Space
import com.bhangarkhata.app.ui.theme.serifFamily
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Sign in with an SMS code to a mobile number, or with Google. */
@Composable
fun SignInScreen() {
    val viewModel: SignInViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AccountPage {
        SectionCard {
            if (!state.codeSent) {
                TextInput(
                    value = state.phone,
                    onValueChange = viewModel::setPhone,
                    label = stringResource(Res.string.auth_phone),
                    keyboardType = KeyboardType.Phone,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    shape = ButtonShape,
                    onClick = viewModel::sendCode,
                    enabled = !state.busy && state.phone.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    if (state.busy) Busy() else {
                        Icon(Icons.Rounded.Sms, null)
                        Spacer(Modifier.width(Space.s))
                        Text(stringResource(Res.string.auth_send_code))
                    }
                }
            } else {
                Text(
                    stringResource(Res.string.auth_code_sent, state.phone),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextInput(
                    value = state.code,
                    onValueChange = viewModel::setCode,
                    label = stringResource(Res.string.auth_code),
                    keyboardType = KeyboardType.NumberPassword,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    shape = ButtonShape,
                    onClick = viewModel::verify,
                    enabled = !state.busy && state.code.length == 6,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    if (state.busy) Busy() else Text(stringResource(Res.string.auth_verify))
                }
                Row {
                    TextButton(onClick = viewModel::changeNumber) { Text(stringResource(Res.string.auth_change_number)) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = viewModel::sendCode, enabled = !state.busy) { Text(stringResource(Res.string.auth_resend)) }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = Space.s)) {
            HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                stringResource(Res.string.auth_or),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Space.m)
            )
            HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        }

        OutlinedButton(
            shape = ButtonShape,
            onClick = viewModel::google,
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text("G", style = MaterialTheme.typography.titleMedium.copy(fontFamily = serifFamily()), color = BrandColors.Rust)
            Spacer(Modifier.width(Space.s))
            Text(stringResource(Res.string.auth_google))
        }

        state.problem?.let { ProblemText(it) }
    }
}

/** Signed in, no business yet: join the one they're invited to, or start the family's khata. */
@Composable
fun BusinessSetupScreen() {
    val viewModel: BusinessSetupViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val who = viewModel.user?.let { it.phone ?: it.email ?: it.label }.orEmpty()

    AccountPage {
        Text(
            stringResource(Res.string.biz_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        if (who.isNotBlank()) {
            Text(
                stringResource(Res.string.biz_signed_in_as, who),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (state.checking) {
            Box(Modifier.fillMaxWidth().padding(Space.l), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }

        state.invites.forEach { business ->
            SectionCard(title = business.name, icon = Icons.Rounded.Groups) {
                Text(
                    stringResource(Res.string.biz_invited),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    shape = ButtonShape,
                    onClick = { viewModel.join(business) },
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(Res.string.biz_join, business.name)) }
            }
        }

        if (!state.checking) {
            SectionCard(title = stringResource(Res.string.biz_create), icon = Icons.Rounded.Storefront) {
                Text(
                    stringResource(Res.string.biz_create_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextInput(state.name, viewModel::setName, stringResource(Res.string.biz_name), Modifier.fillMaxWidth())
                Button(
                    shape = ButtonShape,
                    onClick = viewModel::create,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth()
                ) { if (state.busy) Busy() else Text(stringResource(Res.string.biz_create)) }
            }
            Text(
                stringResource(Res.string.biz_join_hint, who),
                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (state.failed) ProblemText(AuthProblem.OFFLINE, Res.string.biz_failed)
            Row {
                TextButton(onClick = viewModel::check) { Text(stringResource(Res.string.biz_check_again)) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = viewModel::signOut) {
                    Text(stringResource(Res.string.family_sign_out), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** The paper page both account screens sit on: the name in serif, a double rule, then the form. */
@Composable
private fun AccountPage(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = Space.xl, vertical = Space.xxl),
            verticalArrangement = Arrangement.spacedBy(Space.m)
        ) {
            Spacer(Modifier.height(Space.xl))
            IconBadge(Icons.Rounded.Storefront, BrandColors.Rust, size = 56.dp, modifier = Modifier.align(Alignment.CenterHorizontally))
            Text(
                stringResource(Res.string.app_name),
                style = MaterialTheme.typography.displaySmall.copy(fontFamily = serifFamily(), fontSize = 40.sp),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                stringResource(Res.string.auth_tagline),
                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            DoubleRule(Modifier.padding(vertical = Space.s))
            content()
        }
    }
}

@Composable
private fun Busy() {
    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
}

@Composable
private fun ProblemText(problem: AuthProblem, override: org.jetbrains.compose.resources.StringResource? = null) {
    Text(
        stringResource(
            override ?: when (problem) {
                AuthProblem.BAD_NUMBER -> Res.string.auth_problem_bad_number
                AuthProblem.BAD_CODE -> Res.string.auth_problem_bad_code
                AuthProblem.TOO_MANY_TRIES -> Res.string.auth_problem_too_many
                AuthProblem.OFFLINE -> Res.string.auth_problem_offline
                AuthProblem.NOT_SET_UP -> Res.string.auth_problem_not_set_up
                AuthProblem.CANCELLED, AuthProblem.OTHER -> Res.string.auth_problem_other
            }
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error
    )
}
