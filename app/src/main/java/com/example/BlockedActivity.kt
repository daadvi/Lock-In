package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.service.InstallationBlockerHelper
import com.example.ui.components.LockInLogoIcon
import com.example.ui.theme.BlockyFontFamily
import com.example.ui.theme.LockInTheme

internal suspend fun resolveBlockedTargetPackage(
    context: android.content.Context,
    packageName: String?,
    appName: String,
    blacklistRestricted: Boolean
): String? {
    if (!packageName.isNullOrBlank() && packageName != context.packageName) return packageName
    if (!blacklistRestricted) return packageName
    return withContext(Dispatchers.IO) {
        com.example.service.PlayStoreBlacklistManager.findInstalledPackageForBlacklist(context, appName)
    }
}

class BlockedActivity : ComponentActivity() {

    private val packageNameState = mutableStateOf<String?>(null)
    private val appNameState = mutableStateOf("Rede Social")
    private val blockedReasonState = mutableStateOf<String?>(null)
    private val isDepletedLimitState = mutableStateOf(false)
    private val isBlacklistRestrictedState = mutableStateOf(false)
    private var targetLookupJob: Job? = null

    private fun extractIntentData(srcIntent: Intent?) {
        if (srcIntent == null) return
        targetLookupJob?.cancel()

        val pkg = srcIntent.getStringExtra(EXTRA_PACKAGE_NAME)
            ?: srcIntent.getStringExtra("EXTRA_PACKAGE_NAME")
            ?: srcIntent.getStringExtra(EXTRA_PROHIBITED_PACKAGE)

        val appName = srcIntent.getStringExtra(EXTRA_APP_NAME)
            ?: srcIntent.getStringExtra("EXTRA_APP_NAME")
            ?: srcIntent.getStringExtra(EXTRA_BLOCKED_TARGET)
            ?: if (InstallationBlockerHelper.isInstallerPackage(pkg)) {
                InstallationBlockerHelper.DEFAULT_APP_NAME
            } else "Rede Social"

        val reason = srcIntent.getStringExtra(EXTRA_BLOCKED_REASON)
            ?: srcIntent.getStringExtra("EXTRA_BLOCKED_REASON")
            ?: if (InstallationBlockerHelper.isInstallerPackage(pkg)) {
                InstallationBlockerHelper.DEFAULT_BLOCKED_REASON
            } else null

        val isDepleted = srcIntent.getBooleanExtra(EXTRA_IS_DEPLETED_LIMIT, false) ||
                srcIntent.getBooleanExtra("EXTRA_IS_DEPLETED_LIMIT", false)

        val isExplicitBlacklist = srcIntent.getBooleanExtra(EXTRA_IS_BLACKLIST_RESTRICTED, false) ||
                srcIntent.getBooleanExtra("EXTRA_IS_BLACKLIST_RESTRICTED", false)

        val isBlacklistMatch = (pkg != null && com.example.service.PlayStoreBlacklistManager.isAppOrPackageBlacklisted(this, pkg) != null) ||
                (reason?.contains("blacklist", ignoreCase = true) == true) ||
                (reason?.contains("lista de bloqueio", ignoreCase = true) == true) ||
                (reason?.contains("proibido", ignoreCase = true) == true) ||
                (appName.contains("Blacklist", ignoreCase = true)) ||
                (appName.contains("Proibido", ignoreCase = true))

        packageNameState.value = pkg
        appNameState.value = appName
        blockedReasonState.value = reason
        isDepletedLimitState.value = isDepleted
        isBlacklistRestrictedState.value = isExplicitBlacklist || isBlacklistMatch
        if (isBlacklistRestrictedState.value && (pkg.isNullOrBlank() || pkg == packageName)) {
            targetLookupJob = lifecycleScope.launch {
                packageNameState.value = resolveBlockedTargetPackage(this@BlockedActivity, pkg, appName, true)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIntentData(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (com.example.service.DeviceAdminManager.isUninstallAuthorized(this)) {
            finish()
            return
        }
        enableEdgeToEdge()
        extractIntentData(intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)

        // Tapjacking / overlay snooping protection
        window.decorView.filterTouchesWhenObscured = true

        // Strict security: Back press must go to home launcher, NEVER back into the blocked app
        val goHomeAction = {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(homeIntent)
            finishAndRemoveTask()
        }

        onBackPressedDispatcher.addCallback(this) {
            goHomeAction()
        }

        val onUninstallAction: (String?) -> Unit = { targetPkg ->
            lifecycleScope.launch {
            val pkgToUninstall = if (!targetPkg.isNullOrBlank()) {
                targetPkg
            } else {
                resolveBlockedTargetPackage(this@BlockedActivity, packageNameState.value, appNameState.value, true)
            }

            if (!pkgToUninstall.isNullOrBlank()) {
                try {
                    com.example.service.LockInAccessibilityService.allowTemporaryUninstall(pkgToUninstall)
                    val uninstallIntent = Intent(Intent.ACTION_DELETE).apply {
                        data = Uri.parse("package:$pkgToUninstall")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    startActivity(uninstallIntent)
                } catch (_: Exception) {
                    try {
                        com.example.service.LockInAccessibilityService.allowTemporaryUninstall(pkgToUninstall)
                        val detailsIntent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.parse("package:$pkgToUninstall")
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        startActivity(detailsIntent)
                    } catch (_: Exception) {}
                }
            } else {
                try {
                    val manageAppsIntent = Intent(android.provider.Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    startActivity(manageAppsIntent)
                } catch (_: Exception) {
                    goHomeAction()
                }
            }
            }
        }

        val prefs = LockInApplication.instance.userPreferences
        val customColor = try {
            Color(prefs.textColorHex.value.toColorInt())
        } catch (_: Exception) {
            com.example.ui.theme.CmfDefaultOrange
        }

        setContent {
            val themeMode by prefs.themeMode.collectAsStateWithLifecycle()
            LockInTheme(customTextColor = customColor, themeMode = themeMode) {
                BlockedScreen(
                    blockedTarget = appNameState.value,
                    prohibitedPackage = packageNameState.value,
                    blockedReason = blockedReasonState.value,
                    isDepletedLimit = isDepletedLimitState.value,
                    isBlacklistRestricted = isBlacklistRestrictedState.value,
                    accentColor = MaterialTheme.colorScheme.primary,
                    onGoHome = goHomeAction,
                    onOpenLockIn = {
                        val lockInIntent = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        startActivity(lockInIntent)
                        finish()
                    },
                    onUninstallApp = onUninstallAction
                )
            }
        }
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        if (isInMultiWindowMode) {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(homeIntent)
            finishAndRemoveTask()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (isInPictureInPictureMode) {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(homeIntent)
            finishAndRemoveTask()
        }
    }

    companion object {
        const val EXTRA_BLOCKED_TARGET = "extra_blocked_target"
        const val EXTRA_PROHIBITED_PACKAGE = "extra_prohibited_package"

        const val EXTRA_PACKAGE_NAME = "EXTRA_PACKAGE_NAME"
        const val EXTRA_APP_NAME = "EXTRA_APP_NAME"
        const val EXTRA_BLOCKED_REASON = "EXTRA_BLOCKED_REASON"

        const val EXTRA_IS_DEPLETED_LIMIT = "EXTRA_IS_DEPLETED_LIMIT"
        const val EXTRA_IS_BLACKLIST_RESTRICTED = "EXTRA_IS_BLACKLIST_RESTRICTED"

        val MOTIVATIONAL_PHRASES = listOf(
            "Veja o que está pendente",
            "Você não precisa estar sempre no telefone",
            "Concentre-se no que realmente importa agora",
            "O tempo que você economiza hoje constrói o seu amanhã",
            "Respire fundo e viva o momento presente",
            "Verifique suas tarefas prioritárias para hoje",
            "Que tal mandar uma mensagem para alguém especial ou ler um livro?",
            "Você tem controle sobre o seu tempo",
            "Desconecte-se para se reconectar",
            "Domine a si mesmo antes de tentar dominar o mundo"
        )
    }
}

@Composable
fun BlockedScreen(
    blockedTarget: String,
    prohibitedPackage: String? = null,
    blockedReason: String? = null,
    isDepletedLimit: Boolean = false,
    isBlacklistRestricted: Boolean = false,
    accentColor: Color,
    onGoHome: () -> Unit,
    onOpenLockIn: () -> Unit,
    onUninstallApp: (String?) -> Unit = {}
) {
    // Intercept back key and back gesture to send directly to Home launcher
    BackHandler {
        onGoHome()
    }

    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val screenBg = colors.background
    val cardBg = colors.surface
    val cardBorder = colors.outlineVariant
    val textColor = colors.onSurface
    val subtextColor = colors.onSurfaceVariant
    val innerCardBg = colors.surfaceVariant

    // User requirement:
    // If an app in the Play Store blacklist is installed or opened:
    // Show a pop-up saying it's blocked, with no unlock, no password, no phrase,
    // and the only available action is the button to uninstall the app.
    if (isBlacklistRestricted) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = screenBg
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.75f))
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth(0.92f)
                        .verticalScroll(rememberScrollState())
                        .background(cardBg, RoundedCornerShape(20.dp))
                        .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(colors.errorContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = null,
                            tint = colors.onErrorContainer,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Bloqueio da Play Store",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = BlockyFontFamily,
                            color = colors.error
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = blockedTarget,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = BlockyFontFamily,
                        color = textColor,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(innerCardBg, RoundedCornerShape(12.dp))
                            .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Você incluiu este app na lista de bloqueio da Play Store. A regra impede abrir o app, mesmo com a senha ou a frase de emergência.",
                                fontSize = 15.sp,
                                color = subtextColor,
                                textAlign = TextAlign.Center,
                                lineHeight = 21.sp
                            )
                            if (!prohibitedPackage.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Pacote: $prohibitedPackage",
                                    fontSize = 11.sp,
                                    color = subtextColor,
                                    textAlign = TextAlign.Center,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Buttons: Only Uninstall button and Return to Home button
                    Button(
                        onClick = { onUninstallApp(prohibitedPackage) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("blocked_uninstall_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.error,
                            contentColor = colors.onError
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "Desinstalar aplicativo",
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            letterSpacing = 0.5.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (com.example.service.FriendsPartyManager.isJoined.value) {
                        Button(
                            onClick = {
                                val lockInIntent = Intent(context, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    putExtra("OPEN_SCREEN", "FRIENDS_PANEL")
                                }
                                context.startActivity(lockInIntent)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("blocked_open_friends_panel_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.secondaryContainer,
                                contentColor = colors.onSecondaryContainer
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = colors.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = "Abrir painel de amigos",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    OutlinedButton(
                        onClick = onGoHome,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("blocked_go_home_blacklist_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = textColor
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = subtextColor
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "Voltar à tela inicial",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = textColor
                        )
                    }
                }
            }
        }
        return
    }
    val randomQuote = remember {
        BlockedActivity.MOTIVATIONAL_PHRASES.random()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = screenBg
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Header Row with Logo on top-left and Orange Warning in top-center (Foto 3 request)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Logo do Lock in no canto superior esquerdo
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(accentColor.copy(alpha = 0.12f), CircleShape)
                            .border(1.dp, accentColor.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        LockInLogoIcon(
                            size = 22.dp,
                            tint = accentColor
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Mensagem laranja no centro superior
                    Text(
                        text = if (isDepletedLimit) "Você já excedeu o limite de uso deste app" else (blockedReason ?: "Acesso restrito pelo Lock In"),
                        color = textColor,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = BlockyFontFamily,
                        letterSpacing = 0.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(40.dp)) // Balanço visual simétrico
                }

                // Center Reality Check Card com frase que sempre se alterna no centro (Foto 3)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardBg, RoundedCornerShape(16.dp))
                        .border(1.5.dp, cardBorder, RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .background(accentColor.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                            .border(1.dp, accentColor.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isDepletedLimit) "$blockedTarget • 00:00 ESGOTADO" else "$blockedTarget • BLOQUEADO",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = BlockyFontFamily,
                            color = accentColor,
                            letterSpacing = 0.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = randomQuote,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = BlockyFontFamily,
                        color = textColor,
                        textAlign = TextAlign.Center,
                        lineHeight = 24.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Bottom Actions: Botão 'Voltar para o mundo real' (Foto 3)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onGoHome,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("blocked_go_home_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = colors.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "Voltar à tela inicial",
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            letterSpacing = 0.5.sp
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenLockIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("blocked_open_lock_in_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = textColor
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = subtextColor
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "Abrir desbloqueio de confiança",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                    }
                }
            }
        }
    }
}
