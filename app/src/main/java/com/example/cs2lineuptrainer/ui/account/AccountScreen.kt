package com.example.cs2lineuptrainer.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Switch
import androidx.core.content.ContextCompat
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cs2lineuptrainer.data.auth.UserProfile
import com.example.cs2lineuptrainer.data.cloud.SyncStatus
import java.text.DateFormat
import java.util.Date

// Вкладка «Профиль»: гость видит форму входа и регистрации, вошедший пользователь видит профиль.
@Composable
fun AccountScreen(viewModel: AccountViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val session = state.session
        if (session == null) {
            AuthForm(state.form, viewModel)
        } else {
            ProfileContent(
                session.email, state.profile, state.sync, state.interests, state.remindersEnabled,
                viewModel::onRetryProfile, viewModel::onSyncNow, viewModel::onClearInterests,
                viewModel::onRemindersChanged, viewModel::onTestNotification, viewModel::onSignOut,
            )
        }
    }
}

@Composable
private fun AuthForm(form: AuthFormState, viewModel: AccountViewModel) {
    Column(
        modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Аккаунт", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Без аккаунта работают поиск, тренировка и просмотр комьюнити. " +
                "С аккаунтом прогресс хранится в облаке и не пропадёт при смене телефона.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !form.signUp, onClick = { viewModel.onModeChanged(false) }, label = { Text("Вход") })
            FilterChip(selected = form.signUp, onClick = { viewModel.onModeChanged(true) }, label = { Text("Регистрация") })
        }
        if (form.signUp) {
            OutlinedTextField(
                value = form.name,
                onValueChange = viewModel::onNameChanged,
                label = { Text("Имя (необязательно)") },
                singleLine = true,
                isError = form.nameError != null,
                supportingText = { form.nameError?.let { Text(it) } },
                enabled = !form.submitting,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        OutlinedTextField(
            value = form.email,
            onValueChange = viewModel::onEmailChanged,
            label = { Text("Почта") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            isError = form.emailError != null,
            supportingText = { form.emailError?.let { Text(it) } },
            enabled = !form.submitting,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = form.password,
            onValueChange = viewModel::onPasswordChanged,
            label = { Text("Пароль") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            isError = form.passwordError != null,
            supportingText = { form.passwordError?.let { Text(it) } },
            enabled = !form.submitting,
            modifier = Modifier.fillMaxWidth(),
        )
        form.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        Button(onClick = viewModel::onSubmit, enabled = !form.submitting, modifier = Modifier.fillMaxWidth()) {
            if (form.submitting) {
                CircularProgressIndicator(Modifier.padding(end = 8.dp).size(18.dp), strokeWidth = 2.dp)
            }
            Text(if (form.signUp) "Зарегистрироваться" else "Войти")
        }
    }
}

@Composable
private fun ProfileContent(
    email: String,
    profile: ProfileState,
    sync: SyncStatus,
    interests: InterestsUi,
    remindersEnabled: Boolean,
    onRetry: () -> Unit,
    onSyncNow: () -> Unit,
    onClearInterests: () -> Unit,
    onRemindersChanged: (Boolean) -> Unit,
    onTestNotification: () -> Unit,
    onSignOut: () -> Unit,
) {
    Column(
        modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Профиль", style = MaterialTheme.typography.headlineMedium)
        when (profile) {
            ProfileState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            is ProfileState.Error -> {
                // Сессия есть, а профиль не загрузился (нет сети): показываем то, что знаем локально, и даём повторить.
                Text(email, style = MaterialTheme.typography.titleMedium)
                Text(profile.message, color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = onRetry) { Text("Повторить") }
            }
            is ProfileState.Success -> ProfileCard(profile.profile)
        }
        InterestsCard(interests, onClearInterests)
        SyncCard(sync, onSyncNow)
        RemindersCard(remindersEnabled, onRemindersChanged, onTestNotification)
        Button(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text("Выйти") }
    }
}

// Личная статистика: чем пользователь интересуется больше всего. Полоса показывает долю от самого частого пункта.
@Composable
private fun InterestsCard(interests: InterestsUi, onClear: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Мои интересы", style = MaterialTheme.typography.titleMedium)
            if (interests.total == 0) {
                Text(
                    "Пока пусто. Открывайте лайнапы и тренируйтесь: здесь появится, какие карты и гранаты вам интереснее всего.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Text("Всего действий: ${interests.total}", style = MaterialTheme.typography.bodyMedium)
                Text("Карты", style = MaterialTheme.typography.labelLarge)
                interests.maps.forEach { InterestBar(it, interests.maps.first().count) }
                Text("Гранаты", style = MaterialTheme.typography.labelLarge)
                interests.grenades.forEach { InterestBar(it, interests.grenades.first().count) }
                TextButton(onClick = onClear) { Text("Очистить статистику") }
            }
        }
    }
}

@Composable
private fun InterestBar(line: InterestLine, max: Int) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(line.label, style = MaterialTheme.typography.bodyMedium)
            Text(line.count.toString(), style = MaterialTheme.typography.bodyMedium)
        }
        LinearProgressIndicator(progress = { line.count.toFloat() / max }, modifier = Modifier.fillMaxWidth())
    }
}

// Напоминания о тренировке. Включение запрашивает разрешение на уведомления (Android 13+); если пользователь отказал
// или выключил уведомления в системе, объясняем это и даём кнопку в настройки.
@Composable
private fun RemindersCard(enabled: Boolean, onChange: (Boolean) -> Unit, onTest: () -> Unit) {
    val context = LocalContext.current
    var blocked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        blocked = !granted
        onChange(granted)
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Напоминать о тренировках", style = MaterialTheme.typography.titleMedium)
                    Text("Если не тренировались двое суток", style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { wanted ->
                        blocked = false
                        val needsAsk = wanted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        if (needsAsk) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else onChange(wanted)
                    },
                )
            }
            if (blocked) {
                Text(
                    "Уведомления запрещены. Разрешите их в настройках приложения, чтобы получать напоминания.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                }) { Text("Открыть настройки") }
            }
            TextButton(onClick = onTest) { Text("Показать тестовое уведомление") }
        }
    }
}

// Состояние облачного прогресса: когда последний раз синхронизировалось или что пошло не так.
@Composable
private fun SyncCard(sync: SyncStatus, onSyncNow: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Облачный прогресс", style = MaterialTheme.typography.titleMedium)
            when (sync) {
                SyncStatus.Idle -> Text("Прогресс ещё не синхронизировался", style = MaterialTheme.typography.bodyMedium)
                SyncStatus.Syncing -> Text("Синхронизация…", style = MaterialTheme.typography.bodyMedium)
                is SyncStatus.Done -> Text(
                    "Синхронизировано: ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(sync.at))}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                is SyncStatus.Failed -> Text(sync.message, color = MaterialTheme.colorScheme.error)
            }
            OutlinedButton(onClick = onSyncNow, enabled = sync != SyncStatus.Syncing) { Text("Синхронизировать") }
        }
    }
}

@Composable
private fun ProfileCard(profile: UserProfile) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(profile.displayName.ifBlank { "Игрок" }, style = MaterialTheme.typography.titleLarge)
            Text(profile.email, style = MaterialTheme.typography.bodyLarge)
            profile.createdAt?.let {
                Text(
                    "Регистрация: ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it))}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
