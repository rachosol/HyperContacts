package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.GppMaybe
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.configureAppCheck
import com.example.service.HyperCallScreeningService
import com.example.service.InCallStateHolder
import com.example.ui.HyperContactsViewModel
import com.example.ui.components.HyperDialpadSheet
import com.example.ui.components.SuspiciousCallAlertDialog
import com.example.ui.screens.ContactDetailScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.FilteredHistoryScreen
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.RecentsScreen
import com.example.ui.screens.RecordingsScreen
import com.example.ui.theme.HyperBlue
import com.example.ui.theme.HyperContactsTheme
import com.example.ui.theme.HyperEmerald

const val ROUTE_RECENTS = "recents"
const val ROUTE_FILTERED_HISTORY = "filtered_history"
const val ROUTE_CONTACTS = "contacts"
const val ROUTE_RECORDINGS = "recordings"
const val ROUTE_PRIVACY = "privacy"
const val ROUTE_CONTACT_DETAIL = "contact_detail/{contactId}"

private data class NavTab(
  val route: String,
  @androidx.annotation.StringRes val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

class MainActivity : FragmentActivity() {
  private val openFilteredHistorySignal = mutableStateOf(false)
  private val incomingDialNumberSignal = mutableStateOf<String?>(null)
  private val openDialpadSignal = mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // Configure Firebase App Check before UI/ViewModel creation
    configureAppCheck(this, intent)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(true)
      setTurnScreenOn(true)
    }
    enableEdgeToEdge()
    checkIncomingIntent(intent)

    setContent {
      HyperContactsTheme {
        HyperContactsRoot(
          openFilteredHistory = openFilteredHistorySignal.value,
          onConsumedOpenFilteredHistory = { openFilteredHistorySignal.value = false },
          pendingDialNumber = incomingDialNumberSignal.value,
          openDialpadRequested = openDialpadSignal.value,
          onConsumedDialIntent = {
            incomingDialNumberSignal.value = null
            openDialpadSignal.value = false
          },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    checkIncomingIntent(intent)
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    (application as? HyperContactsApp)?.onLocaleConfigurationChanged(newConfig)
  }

  private fun checkIncomingIntent(intent: Intent?) {
    if (intent == null) return
    if (intent.getBooleanExtra(HyperCallScreeningService.EXTRA_OPEN_FILTERED_HISTORY, false)) {
      openFilteredHistorySignal.value = true
    }
    when (intent.action) {
      Intent.ACTION_DIAL,
      Intent.ACTION_VIEW -> {
        val number =
          if (intent.data?.scheme == "tel") intent.data?.schemeSpecificPart?.trim().orEmpty()
          else ""
        incomingDialNumberSignal.value = number
        openDialpadSignal.value = true
      }
      Intent.ACTION_CALL_BUTTON -> {
        incomingDialNumberSignal.value = ""
        openDialpadSignal.value = true
      }
    }
  }
}

@Composable
fun HyperContactsRoot(
  viewModel: HyperContactsViewModel = viewModel(),
  openFilteredHistory: Boolean = false,
  onConsumedOpenFilteredHistory: () -> Unit = {},
  pendingDialNumber: String? = null,
  openDialpadRequested: Boolean = false,
  onConsumedDialIntent: () -> Unit = {},
) {
  val context = LocalContext.current
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }

  val contacts by viewModel.contacts.collectAsStateWithLifecycle()
  val filteredContacts by viewModel.filteredContacts.collectAsStateWithLifecycle()
  val contactSources by viewModel.contactSources.collectAsStateWithLifecycle()
  val activeContactSourceKey by viewModel.activeContactSourceKey.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val filteredLogs by viewModel.filteredLogs.collectAsStateWithLifecycle()
  val logFilter by viewModel.logFilter.collectAsStateWithLifecycle()
  val filteredScreeningLogs by viewModel.filteredScreeningLogs.collectAsStateWithLifecycle()
  val totalBlockedCount by viewModel.totalBlockedCount.collectAsStateWithLifecycle()
  val totalCautionCount by viewModel.totalCautionCount.collectAsStateWithLifecycle()
  val historyTab by viewModel.historyTab.collectAsStateWithLifecycle()
  val spamReputations by viewModel.spamReputations.collectAsStateWithLifecycle()
  val recordings by viewModel.recordings.collectAsStateWithLifecycle()
  val blockRules by viewModel.blockRules.collectAsStateWithLifecycle()
  val privacySettings by viewModel.privacySettings.collectAsStateWithLifecycle()
  val recordingState by viewModel.recordingState.collectAsStateWithLifecycle()
  val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
  val suspiciousAlert by viewModel.suspiciousAlert.collectAsStateWithLifecycle()
  val activeInCall by InCallStateHolder.activeCall.collectAsStateWithLifecycle()
  val aiDiagnosticState by viewModel.aiDiagnosticState.collectAsStateWithLifecycle()
  val vaultUnlocked by viewModel.vaultUnlocked.collectAsStateWithLifecycle()
  val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

  var showDialpadSheet by remember { mutableStateOf(false) }
  var dialpadInitialNumber by remember { mutableStateOf("") }

  LaunchedEffect(openDialpadRequested, pendingDialNumber) {
    if (openDialpadRequested) {
      dialpadInitialNumber = pendingDialNumber.orEmpty()
      showDialpadSheet = true
      onConsumedDialIntent()
    }
  }

  val requiredPermissions =
    remember {
      buildList {
        add(Manifest.permission.READ_CONTACTS)
        add(Manifest.permission.WRITE_CONTACTS)
        add(Manifest.permission.CALL_PHONE)
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          add(Manifest.permission.POST_NOTIFICATIONS)
        }
      }.toTypedArray()
    }

  fun refreshPermissionFlags() {
    val hasContacts =
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
        PackageManager.PERMISSION_GRANTED
    val hasAudio =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    viewModel.updatePermissionFlags(hasContacts, hasAudio)
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
      refreshPermissionFlags()
      if (result[Manifest.permission.READ_CONTACTS] == true) {
        viewModel.syncDeviceContacts()
      }
    }

  LaunchedEffect(Unit) {
    refreshPermissionFlags()
    val anyMissing =
      requiredPermissions.any {
        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
      }
    if (anyMissing) {
      permissionLauncher.launch(requiredPermissions)
    } else {
      viewModel.syncDeviceContacts()
    }
  }

  LaunchedEffect(statusMessage) {
    val msg = statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearStatusMessage()
  }

  val tabs =
    remember {
      listOf(
        NavTab(ROUTE_RECENTS, R.string.nav_recents, Icons.Filled.Call, Icons.Outlined.Call),
        NavTab(
          ROUTE_FILTERED_HISTORY,
          R.string.nav_filtered,
          Icons.Filled.GppMaybe,
          Icons.Outlined.GppMaybe,
        ),
        NavTab(ROUTE_CONTACTS, R.string.nav_contacts, Icons.Filled.Contacts, Icons.Outlined.Contacts),
        NavTab(ROUTE_RECORDINGS, R.string.nav_recordings, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
        NavTab(ROUTE_PRIVACY, R.string.nav_privacy, Icons.Filled.Shield, Icons.Outlined.Shield),
      )
    }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route
  val showChrome = currentRoute in tabs.map { it.route }

  fun navigateToTab(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  LaunchedEffect(openFilteredHistory) {
    if (openFilteredHistory) {
      navigateToTab(ROUTE_FILTERED_HISTORY)
      onConsumedOpenFilteredHistory()
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Row(modifier = Modifier.fillMaxSize()) {
      if (useRail && showChrome) {
        NavigationRail(
          containerColor = MaterialTheme.colorScheme.surface,
          modifier = Modifier.testTag("navigation_rail"),
        ) {
          tabs.forEach { tab ->
            val selected = currentRoute == tab.route
            val label = androidx.compose.ui.res.stringResource(tab.labelRes)
            NavigationRailItem(
              selected = selected,
              onClick = { navigateToTab(tab.route) },
              icon = {
                Icon(
                  imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                  contentDescription = label,
                )
              },
              label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              modifier = Modifier.testTag("nav_tab_${tab.route}"),
            )
          }
        }
      }

      Scaffold(
        modifier = Modifier.weight(1f).fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
          if (currentRoute == ROUTE_RECENTS || currentRoute == ROUTE_CONTACTS) {
            FloatingActionButton(
              onClick = {
                dialpadInitialNumber = ""
                showDialpadSheet = true
              },
              containerColor = HyperBlue,
              contentColor = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.testTag("fab_dialpad"),
            ) {
              Icon(
                Icons.Filled.Dialpad,
                contentDescription = androidx.compose.ui.res.stringResource(R.string.cd_dialpad),
              )
            }
          }
        },
        bottomBar = {
          if (!useRail && showChrome) {
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              modifier = Modifier.navigationBarsPadding().testTag("bottom_navigation_bar"),
            ) {
              tabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val label = androidx.compose.ui.res.stringResource(tab.labelRes)
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateToTab(tab.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = label,
                    )
                  },
                  label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                  modifier = Modifier.testTag("nav_tab_${tab.route}"),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          activeInCall?.let { callState ->
            Surface(
              color = HyperEmerald,
              contentColor = Color.White,
              modifier =
                Modifier.fillMaxWidth()
                  .clickable {
                    context.startActivity(
                      Intent(context, InCallActivity::class.java).apply {
                        addFlags(
                          Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                        )
                      }
                    )
                  }
                  .testTag("return_to_call_banner"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.Call,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text =
                    androidx.compose.ui.res.stringResource(
                      R.string.incall_return_banner,
                      callState.callerDisplayName?.takeIf { it.isNotBlank() } ?: callState.phoneNumber,
                    ),
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
          Box(modifier = Modifier.weight(1f).fillMaxSize()) {
            NavHost(
              navController = navController,
              startDestination = ROUTE_RECENTS,
            ) {
            composable(ROUTE_RECENTS) {
              RecentsScreen(
                logs = filteredLogs,
                activeFilter = logFilter,
                privacySettings = privacySettings,
                onSelectFilter = viewModel::setLogFilter,
                onCallNumber = { num ->
                  val hasCallPerm =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
                      PackageManager.PERMISSION_GRANTED
                  viewModel.launchDialerOrCall(num, hasCallPerm)
                },
                onOpenDialpad = {
                  dialpadInitialNumber = ""
                  showDialpadSheet = true
                },
                onOpenFilteredHistory = { navigateToTab(ROUTE_FILTERED_HISTORY) },
                onDeleteLog = viewModel::deleteCallLog,
                onClearAllLogs = viewModel::clearAllLogs,
              )
            }

            composable(ROUTE_FILTERED_HISTORY) {
              FilteredHistoryScreen(
                logs = filteredScreeningLogs,
                reputations = spamReputations,
                activeTab = historyTab,
                onSelectTab = viewModel::setHistoryTab,
                onMarkSafe = viewModel::markNumberAsSafe,
                onReportSpam = { num -> viewModel.reportNumberAsSpam(num) },
                onDeleteLog = viewModel::deleteCallLog,
                onDeleteReputation = viewModel::deleteReputation,
                onDeleteGroupLogs = viewModel::deleteCallLogs,
                totalBlockedCount = totalBlockedCount,
                totalCautionCount = totalCautionCount,
              )
            }

            composable(ROUTE_CONTACTS) {
              ContactsScreen(
                contacts = filteredContacts,
                searchQuery = searchQuery,
                onSearchQueryChange = viewModel::setSearchQuery,
                onSyncDeviceContacts = {
                  val hasContacts =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
                      PackageManager.PERMISSION_GRANTED
                  if (hasContacts) {
                    viewModel.syncDeviceContacts()
                  } else {
                    permissionLauncher.launch(
                      arrayOf(
                        Manifest.permission.READ_CONTACTS,
                        Manifest.permission.WRITE_CONTACTS,
                      )
                    )
                  }
                },
                onSelectContact = { contactId ->
                  viewModel.selectContactDetail(contactId)
                  navController.navigate("contact_detail/$contactId") {
                    launchSingleTop = true
                  }
                },
                onCallContact = { num ->
                  val hasCallPerm =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
                      PackageManager.PERMISSION_GRANTED
                  viewModel.launchDialerOrCall(num, hasCallPerm)
                },
                onSaveContact = viewModel::saveContact,
                contactSources = contactSources,
                activeSourceKey = activeContactSourceKey,
                selectedSyncAccountKeys = privacySettings.selectedContactSyncAccounts,
                onSelectSourceFilter = viewModel::setActiveContactSourceFilter,
                onApplySyncAccounts = viewModel::updateSelectedSyncAccountsAndSync,
                onOpenSourcesSheet = viewModel::refreshContactSources,
              )
            }

            composable(ROUTE_RECORDINGS) {
              RecordingsScreen(
                recordings = recordings,
                recordingState = recordingState,
                playbackState = playbackState,
                privacySettings = privacySettings,
                vaultUnlocked = vaultUnlocked,
                onUnlockVault = viewModel::unlockVault,
                onUnlockVaultWithBiometric = viewModel::unlockVaultWithBiometric,
                onLockVault = viewModel::lockVault,
                onStartRecording = { number, name ->
                  val hasAudio =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                      PackageManager.PERMISSION_GRANTED
                  if (hasAudio) {
                    viewModel.startRecordingForActiveCall(number, name)
                  } else {
                    permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                  }
                },
                onStopRecording = { viewModel.stopAudioRecording() },
                onTogglePlay = viewModel::toggleRecordingPlayback,
                onTogglePlaybackOutput = viewModel::togglePlaybackAudioOutput,
                onToggleVoiceBoost = viewModel::togglePlaybackVoiceBoost,
                onDisposeRecordingsScreen = viewModel::stopPlaybackAndRestoreAudio,
                onCycleSpeed = viewModel::cyclePlaybackSpeed,
                onSeek = viewModel::seekPlayback,
                onDeleteRecording = viewModel::deleteRecording,
                onDeleteRecordings = viewModel::deleteRecordings,
                onShowMessage = viewModel::showMessage,
              )
            }

            composable(ROUTE_PRIVACY) {
              val bioUnavailableMsg =
                androidx.compose.ui.res.stringResource(R.string.msg_biometric_unavailable)
              PrivacyScreen(
                privacySettings = privacySettings,
                rules = blockRules,
                aiDiagnosticState = aiDiagnosticState,
                onUpdatePrivacy = viewModel::updatePrivacy,
                onSetAutoRecordMode = viewModel::setAutoRecordMode,
                onAddRule = viewModel::addSmartRule,
                onToggleRule = viewModel::toggleRuleEnabled,
                onDeleteRule = viewModel::deleteRule,
                onConfigureVaultPin = viewModel::configureVaultPin,
                onConfigureVaultBiometric = viewModel::configureVaultBiometric,
                onBiometricUnavailable = { viewModel.showMessage(bioUnavailableMsg) },
                onTestAiScreening = viewModel::testAiCallScreening,
                onClearAiDiagnostic = viewModel::clearAiDiagnosticState,
                onOpenFilteredHistory = { navigateToTab(ROUTE_FILTERED_HISTORY) },
                onSaveSimulatedCall = viewModel::saveSimulatedCallToHistory,
              )
            }

            composable(
              route = ROUTE_CONTACT_DETAIL,
              arguments = listOf(navArgument("contactId") { type = NavType.LongType }),
            ) { backStackEntry ->
              val contactId = backStackEntry.arguments?.getLong("contactId") ?: -1L
              LaunchedEffect(contactId) {
                if (contactId >= 0L) {
                  viewModel.selectContactDetail(contactId)
                }
              }
              val contactDetailState by viewModel.contactDetailUiState.collectAsStateWithLifecycle()
              val contactLogs by viewModel.contactDetailLogs.collectAsStateWithLifecycle()
              val contactRecordings by
                viewModel.contactDetailRecordings.collectAsStateWithLifecycle()

              ContactDetailScreen(
                uiState = contactDetailState,
                logs = contactLogs,
                recordings = contactRecordings,
                onBack = { navController.popBackStack() },
                onCall = { num ->
                  val hasCallPerm =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
                      PackageManager.PERMISSION_GRANTED
                  viewModel.launchDialerOrCall(num, hasCallPerm)
                },
                onSaveContact = viewModel::saveContact,
                onToggleFavorite = viewModel::toggleFavorite,
                onToggleVip = viewModel::toggleVipBypass,
                onToggleAutoRecord = viewModel::toggleContactAutoRecord,
                onToggleBlocked = viewModel::toggleContactBlocked,
                onDelete = viewModel::deleteContact,
                onPlayRecording = { rec ->
                  viewModel.toggleRecordingPlayback(rec)
                  navigateToTab(ROUTE_RECORDINGS)
                },
              )
            }
          }
          }
        }
      }
    }

    if (showDialpadSheet) {
      HyperDialpadSheet(
        contacts = contacts,
        initialNumber = dialpadInitialNumber,
        onDismiss = { showDialpadSheet = false },
        onCallNumber = { num ->
          val hasCallPerm =
            ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
              PackageManager.PERMISSION_GRANTED
          viewModel.launchDialerOrCall(num, hasCallPerm)
        },
      )
    }

    suspiciousAlert?.let { alert ->
      SuspiciousCallAlertDialog(
        alert = alert,
        onMarkSafe = { viewModel.markNumberAsSafe(alert.phoneNumber) },
        onReportSpam = { viewModel.reportNumberAsSpam(alert.phoneNumber, alert.reason) },
        onDismiss = viewModel::dismissSuspiciousAlert,
      )
    }
  }
}
