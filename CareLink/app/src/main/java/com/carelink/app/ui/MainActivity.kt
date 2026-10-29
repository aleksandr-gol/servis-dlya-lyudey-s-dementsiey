package com.carelink.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.carelink.app.CareApp
import com.carelink.app.data.Prefs
import com.carelink.app.data.Repo
import com.carelink.app.data.Role
import com.carelink.app.sync.SyncWorker
import com.carelink.app.ui.child.ChildHome
import com.carelink.app.ui.parent.ParentHome
import com.carelink.app.ui.start.ChildPairScreen
import com.carelink.app.ui.start.ParentAuthScreen
import com.carelink.app.ui.start.RoleScreen
import com.carelink.app.ui.theme.CareTheme
import kotlinx.coroutines.launch

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 1. Главная Activity — точка входа приложения.
// ═══════════════════════════════════════════════════════════════════════
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        setContent {
            CareTheme {
                if (CareApp.firebaseReady) AppRoot(prefs) else LocalRoot(prefs)
            }
        }
    }
}

private sealed interface Screen {
    data object ChooseRole : Screen
    data object ParentAuth : Screen
    data object ChildPair : Screen
    data class Parent(val fid: String) : Screen
    data class Child(val fid: String) : Screen
}

private fun startScreen(p: Prefs): Screen {
    val fid = p.familyId
    return when {
        fid != null && p.role == Role.PARENT && Repo.auth.currentUser != null -> Screen.Parent(fid)
        fid != null && p.role == Role.CHILD -> Screen.Child(fid)
        else -> Screen.ChooseRole
    }
}

@Composable
private fun AppRoot(prefs: Prefs) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf(startScreen(prefs)) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        when (val s = screen) {
            Screen.ChooseRole -> RoleScreen(
                onParent = { screen = Screen.ParentAuth },
                onChild = { screen = Screen.ChildPair },
            )

            Screen.ParentAuth -> ParentAuthScreen(onBack = { screen = Screen.ChooseRole }) { uid ->
                prefs.role = Role.PARENT
                prefs.familyId = uid
                scope.launch { runCatching { Repo.saveFcmToken(uid, Role.PARENT) } }
                screen = Screen.Parent(uid)
            }

            Screen.ChildPair -> ChildPairScreen(onBack = { screen = Screen.ChooseRole }) { fid ->
                prefs.role = Role.CHILD
                prefs.familyId = fid
                scope.launch { runCatching { Repo.saveFcmToken(fid, Role.CHILD) } }
                SyncWorker.schedulePeriodic(ctx)
                SyncWorker.runNow(ctx)
                screen = Screen.Child(fid)
            }

            is Screen.Parent -> ParentHome(s.fid, prefs, onLogout = { screen = Screen.ChooseRole })
            is Screen.Child -> ChildHome(s.fid, prefs, onExit = { screen = Screen.ChooseRole })
        }
    }
}
