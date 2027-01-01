package com.fieldix.app

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.CancellationSignal
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.widget.Toast
import com.fieldix.app.data.FieldixDatabase
import com.fieldix.app.data.ProjectStore
import com.fieldix.app.data.DailyExcelWorker
import com.fieldix.app.data.FieldixDao
import com.fieldix.app.data.WaypointEntity
import com.fieldix.app.data.LithologyEntity
import com.fieldix.app.data.MinAltEntity
import com.fieldix.app.data.StructuralEntity
import com.fieldix.app.data.FaultEntity
import com.fieldix.app.data.SampleDescEntity
import com.fieldix.app.data.FieldPointEntity
import com.fieldix.app.data.migrateLegacyFieldData
import com.fieldix.app.licensing.LicenseManager
import com.fieldix.app.licensing.LicenseScreen
import com.fieldix.app.licensing.AccountEntryScreen

private const val DEFAULT_THEME = "light"
private var activeThemeKey by mutableStateOf(DEFAULT_THEME)

/** One complete palette for a theme. */
internal data class ThemePalette(
    val isDark: Boolean,
    val navy: Color,      // screen background
    val card: Color,      // card surface
    val menuCard: Color,  // selected card
    val accent: Color,    // buttons, title, active marks
    val formBg: Color,    // form background
    val text: Color,      // text on the screen background
    val menuText: Color,  // text on a selected card
    val secondary: Color, // helper text
)

private fun argb(hex: Long): Color = Color(hex)

/** Neutral editorial surfaces, mineral-inspired accents, and high-contrast text. */
private fun mineralPalette(
    dark: Boolean, bg: Long, card: Long, selected: Long, accent: Long, text: Long, muted: Long
): ThemePalette = ThemePalette(dark, argb(bg), argb(card), argb(selected), argb(accent), argb(bg), argb(text), argb(text), argb(muted))

private val THEMES: Map<String, ThemePalette> = mapOf(
    "dark" to mineralPalette(true, 0xFF111719, 0xFF1B2423, 0xFF234035, 0xFFA1E5BD, 0xFFE2E9E5, 0xFFA0AEA8),
    "light" to mineralPalette(false, 0xFFF4F6F9, 0xFFFFFFFF, 0xFFE2ECF7, 0xFF2469B8, 0xFF18283C, 0xFF53657C),
    "earth" to mineralPalette(false, 0xFFF4EEE3, 0xFFFBF7EB, 0xFFE5D7C3, 0xFF805333, 0xFF3A362C, 0xFF6F604D),
    "hybrid" to mineralPalette(false, 0xFFEDF1F3, 0xFFFFFFFF, 0xFFE4F2EF, 0xFF176B5D, 0xFF20343C, 0xFF52666E),
)

/** Migrate the old 15 choices to their closest new theme; do not reset other preferences. */
private fun normalizeThemeKey(key: String?): String = when (key) {
    "dark", "amber", "s_slate", "s_amber", "autumn" -> "dark"
    "earth", "desert", "s_desert", "summer" -> "earth"
    "hybrid", "forest", "s_forest", "spring" -> "hybrid"
    "light", "slate", "mist", "s_mist", "winter", "telegram" -> "light"
    else -> DEFAULT_THEME
}

internal fun pal(): ThemePalette = THEMES.getValue(normalizeThemeKey(activeThemeKey))
private val Navy: Color get() = pal().navy
private val CardSurface: Color get() = pal().card
internal val MenuCardSurface: Color get() = pal().menuCard
internal var activeWptKey: String = "next_wpt"

internal val MineralGreen: Color get() = pal().accent
private val FormBackground: Color get() = pal().formBg
internal val LightText: Color get() = pal().text
private val MenuText: Color get() = pal().menuText
private val SecondaryText: Color get() = pal().secondary
/** Muted text drawn directly on the screen background (not inside a card). */
internal val SubtleText: Color get() = MenuText.copy(alpha = 0.72f)
private const val PREFS = "fieldix_local_data"
private const val PREF_DEFAULT_GEOLOGIST = "default_geologist"
private const val PREF_KEEP_SCREEN_ON = "keep_screen_on"
private const val PREF_AUTO_GPS = "auto_gps"
private const val PREF_LANGUAGE = "app_language"
private const val POINTS_KEY = "wp_points"
private const val LITHOLOGY_KEY = "lithology_records"
private const val MIN_ALT_KEY = "min_alt_records"
private const val STRUCTURAL_KEY = "structural_records"
private const val FAULT_KEY = "fault_records"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activeWptKey = ProjectStore.nextKey(ProjectStore.activeId(this))
        val appPrefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val storedThemeKey = appPrefs.getString("theme_mode", DEFAULT_THEME)
        activeThemeKey = normalizeThemeKey(storedThemeKey)
        if (storedThemeKey != activeThemeKey) {
            appPrefs.edit().putString("theme_mode", activeThemeKey).apply()
        }
        activeLanguage = appPrefs.getString(PREF_LANGUAGE, "fa") ?: "fa"
        setContent {
            val scheme = if (pal().isDark) darkColorScheme(
                primary = MineralGreen, onPrimary = OnAccent,
                secondary = Color(0xFF4D7188), onSecondary = Color.White,
                background = FormBackground, onBackground = LightText,
                surface = CardSurface, onSurface = LightText,
                surfaceVariant = pal().menuCard, onSurfaceVariant = SecondaryText
            ) else lightColorScheme(
                primary = MineralGreen, onPrimary = OnAccent,
                secondary = Color(0xFF1D4966), onSecondary = Color.White,
                background = FormBackground, onBackground = LightText,
                surface = CardSurface, onSurface = LightText,
                surfaceVariant = pal().menuCard, onSurfaceVariant = SecondaryText
            )
            CompositionLocalProvider(
                LocalLayoutDirection provides (if (activeLanguage == "en") LayoutDirection.Ltr else LocalLayoutDirection.current)
            ) {
            MaterialTheme(
                colorScheme = scheme,
                shapes = Shapes(
                    extraSmall = RoundedCornerShape(10.dp),
                    small = RoundedCornerShape(10.dp),
                    medium = RoundedCornerShape(14.dp),
                    large = RoundedCornerShape(20.dp)
                )
            ) {
                Box(Modifier.fillMaxSize()) {
                    StrataBackground()
                    val prefs = remember { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
                    var disclosureAccepted by remember { mutableStateOf(prefs.getBoolean(DATA_DISCLOSURE_KEY, false)) }
                    var onboardingDone by remember { mutableStateOf(prefs.getBoolean(ONBOARDING_KEY, false)) }
                    var signedIn by remember { mutableStateOf(LicenseManager.isSignedIn(this@MainActivity)) }
                    val acceptDisclosure: () -> Unit = {
                        prefs.edit().putBoolean(DATA_DISCLOSURE_KEY, true).apply()
                        disclosureAccepted = true
                    }
                    if (!signedIn) {
                        AccountEntryScreen(
                            disclosureAccepted = disclosureAccepted,
                            onAcceptDisclosure = acceptDisclosure,
                            onLanguageChange = { language ->
                                activeLanguage = language
                                prefs.edit().putString(PREF_LANGUAGE, language).apply()
                            },
                            onSignedIn = { signedIn = true }
                        )
                    } else {
                        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                            when {
                                !disclosureAccepted -> DataDisclosureScreen(onAccept = acceptDisclosure)
                                !onboardingDone -> OnboardingScreen(onDone = {
                                    prefs.edit().putBoolean(ONBOARDING_KEY, true).apply()
                                    onboardingDone = true
                                })
                                else -> FieldixApp(onSignedOut = { signedIn = false })
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

/** Quiet, solid background; geological artwork lives in dedicated cards. */
@Composable
private fun StrataBackground() {
    Box(Modifier.fillMaxSize().background(Navy)) {}
}

private data class Section(val name: String, val detail: String)
private val referenceListDefinitions = listOf(
    "rock" to "Lithology | سنگ‌شناسی",
    "color" to "Colour | رنگ",
    "colorModifier" to "Colour Modifier | اصلاح‌کننده رنگ",
    "mineral" to "Mineral | کانی",
    "alterationWeak" to "Alt_Weak | دگرسانی ضعیف",
    "alterationModerate" to "Alt_Modrate | دگرسانی متوسط",
    "alterationStrong" to "Alt_Strong | دگرسانی شدید",
    "structure" to "Structur | ساختار",
    "typeFault" to "Type_Fault | نوع گسل"
)
private val sections = listOf(
    Section("WP & CS", tr("نقاط برداشت و مختصات")),
    Section("Lithology", tr("سنگ‌شناسی و تماس‌ها")),
    Section("MIN & ALT", tr("کانی‌سازی و دگرسانی")),
    Section("Structural", tr("ساختارهای زمین‌شناسی")),
    Section("Fault", tr("اطلاعات گسل‌ها")),
    Section("SMP & DESC", tr("نمونه‌ها و توضیحات"))
)

private data class LithologyRecord(
    val waypoint: String, val lithology: String, val colour: String,
    val colourModifier: String, val contact: String
) {
    fun encode() = listOf(waypoint, lithology, colour, colourModifier, contact).joinToString("|")
}

private fun loadLithology(context: Context): List<LithologyRecord> =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getStringSet(LITHOLOGY_KEY, emptySet())
        ?.mapNotNull { value ->
            val p = value.split("|")
            if (p.size == 5) LithologyRecord(p[0], p[1], p[2], p[3], p[4]) else null
        } ?: emptyList()

private fun saveLithology(context: Context, records: List<LithologyRecord>) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putStringSet(LITHOLOGY_KEY, records.map { it.encode() }.toSet()).apply()
}

private data class MinAltRecord(
    val waypoint: String, val mineralization: String,
    val altWeak: String, val altModerate: String, val altStrong: String
) {
    fun encode() = listOf(waypoint, mineralization, altWeak, altModerate, altStrong).joinToString("|")
}

private fun loadMinAlt(context: Context): List<MinAltRecord> =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getStringSet(MIN_ALT_KEY, emptySet())
        ?.mapNotNull { value ->
            val p = value.split("|")
            if (p.size == 5) MinAltRecord(p[0], p[1], p[2], p[3], p[4]) else null
        } ?: emptyList()

private fun saveMinAlt(context: Context, records: List<MinAltRecord>) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putStringSet(MIN_ALT_KEY, records.map { it.encode() }.toSet()).apply()
}

private data class StructuralRecord(
    val waypoint: String, val structure: String, val azimuth: String,
    val dip: String, val dipDirection: String, val length: String, val thickness: String
) {
    fun encode() = listOf(waypoint, structure, azimuth, dip, dipDirection, length, thickness).joinToString("|")
}

private fun loadStructural(context: Context): List<StructuralRecord> =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getStringSet(STRUCTURAL_KEY, emptySet())
        ?.mapNotNull { value ->
            val p = value.split("|")
            if (p.size == 7) StructuralRecord(p[0], p[1], p[2], p[3], p[4], p[5], p[6]) else null
        } ?: emptyList()

private fun saveStructural(context: Context, records: List<StructuralRecord>) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putStringSet(STRUCTURAL_KEY, records.map { it.encode() }.toSet()).apply()
}

private data class FaultRecord(
    val waypoint: String, val typeFault: String, val azimuth: String,
    val dip: String, val dipDirection: String, val rake: String
) {
    fun encode() = listOf(waypoint, typeFault, azimuth, dip, dipDirection, rake).joinToString("|")
}

private fun loadFaults(context: Context): List<FaultRecord> =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getStringSet(FAULT_KEY, emptySet())
        ?.mapNotNull { value ->
            val p = value.split("|")
            if (p.size == 6) FaultRecord(p[0], p[1], p[2], p[3], p[4], p[5]) else null
        } ?: emptyList()

private fun saveFaults(context: Context, records: List<FaultRecord>) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit().putStringSet(FAULT_KEY, records.map { it.encode() }.toSet()).apply()
}

private data class Waypoint(
    val number: String, val date: String, val geologist: String,
    val profile: String, val x: String, val y: String, val z: String
) {
    fun encode() = listOf(number, date, geologist, profile, x, y, z).joinToString("|")
    companion object {
        fun decode(value: String): Waypoint? {
            val p = value.split("|")
            if (p.size != 7) return null
            return Waypoint(p[0], p[1], p[2], p[3], p[4], p[5], p[6])
        }
    }
}

@Composable
private fun FieldixApp(onSignedOut: () -> Unit) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableStateOf("home") }
    var projectReminderDismissed by rememberSaveable { mutableStateOf(false) }
    var openProjectCreation by rememberSaveable { mutableStateOf(false) }
    val hasNamedProject = ProjectStore.all(context).any { it.id != ProjectStore.DEFAULT_ID }
    fun hasActiveNamedProject(): Boolean = ProjectStore.active(context).id != ProjectStore.DEFAULT_ID
    val canRecordNewPoint = hasActiveNamedProject()
    val registrationPages = setOf("entry", "wp", "fault", "structural", "minalt", "lithology", "section")
    val registrationBlocked = !canRecordNewPoint && page in registrationPages
    val displayPage = if (registrationBlocked) "home" else page
    LaunchedEffect(registrationBlocked) {
        if (registrationBlocked) {
            projectReminderDismissed = false
            page = "home"
        }
    }
    LaunchedEffect(Unit) { DailyExcelWorker.schedule(context.applicationContext) }
    var selected by rememberSaveable { mutableStateOf("") }
    val settingsPrefs = remember(context) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var selectedTheme by rememberSaveable { mutableStateOf(normalizeThemeKey(settingsPrefs.getString("theme_mode", DEFAULT_THEME))) }
    var fontScale by rememberSaveable { mutableFloatStateOf(settingsPrefs.getFloat("font_scale", 1.0f).coerceIn(0.8f, 1.4f)) }
    SideEffect { activeThemeKey = normalizeThemeKey(selectedTheme) }
    LaunchedEffect(Unit) { activeLanguage = settingsPrefs.getString(PREF_LANGUAGE, "fa") ?: "fa" }
    val baseDensity = LocalDensity.current
    val database = remember(context) { FieldixDatabase.getInstance(context) }
    val dao = remember(database) { database.fieldixDao() }
    val scope = rememberCoroutineScope()
    val referenceFileNames = remember(context) {
        mutableStateMapOf<String, String>().apply {
            referenceListDefinitions.forEach { (key, _) ->
                val saved = settingsPrefs.getString("reference_file_" + key, "") ?: ""
                if (saved.isNotBlank()) put(key, saved)
            }
        }
    }
    var activeReferenceKey by rememberSaveable { mutableStateOf("rock") }
    val referencePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val targetKey = activeReferenceKey
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) { XlsxReferenceImporter.importList(context, uri, targetKey) }
                }.onSuccess { imported ->
                    FieldixReferenceData.setImported(imported.values)
                    referenceFileNames[targetKey] = imported.fileName
                    settingsPrefs.edit().putString("reference_file_" + targetKey, imported.fileName).apply()
                    Toast.makeText(context, tr("فهرست این بخش با موفقیت بارگذاری شد."), Toast.LENGTH_LONG).show()
                }.onFailure { error ->
                    Toast.makeText(context, error.message ?: tr("خواندن فهرست ناموفق بود."), Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    LaunchedEffect(context) {
        val savedReferences = withContext(Dispatchers.IO) { XlsxReferenceImporter.loadSaved(context) }
        if (savedReferences != null) FieldixReferenceData.setImported(savedReferences)
    }
    var licenseStatus by remember { mutableStateOf(LicenseManager.getStatus(context)) }
    // LicenseStatus contains localized text; re-read local status when the language changes.
    LaunchedEffect(activeLanguage) { licenseStatus = LicenseManager.getStatus(context) }
    // Open the app without asking for the password again: fetch a fresh code with the saved session.
    LaunchedEffect(Unit) {
        if (!licenseStatus.isValid) {
            val refreshed = withContext(Dispatchers.IO) { LicenseManager.refreshSession(context) }
            if (!refreshed) withContext(Dispatchers.IO) { LicenseManager.startTrial(context) }
            licenseStatus = LicenseManager.getStatus(context)
        }
    }
    var draftWaypoint by remember { mutableStateOf<Waypoint?>(null) }
    val pendingLithology = remember { mutableStateListOf<LithologyRecord>() }
    val pendingMinAlt = remember { mutableStateListOf<MinAltRecord>() }
    val pendingStructural = remember { mutableStateListOf<StructuralRecord>() }
    val pendingFaults = remember { mutableStateListOf<FaultRecord>() }
    val pendingSamples = remember { mutableStateListOf<SampleDescEntity>() }

    BackHandler(enabled = page != "home") {
        page = when (page) {
            "point_detail" -> "recorded"
            else -> "home"
        }
    }

    LaunchedEffect(database) {
        withContext(Dispatchers.IO) { FieldixDatabase.cleanupDeletedProjects(context) }
        if (ProjectStore.activeId(context) == ProjectStore.DEFAULT_ID) migrateLegacyFieldData(context, database)
    }

    val fieldPointRows by dao.observeFieldPoints().collectAsState(initial = emptyList())

    val points = fieldPointRows.map {
        Waypoint(it.wptNo, it.date, it.geologist, it.profileNo, it.xUtm, it.yUtm, it.zUtm)
    }
    val collectionPoints = draftWaypoint?.let { draft -> points.filterNot { it.number == draft.number } + draft } ?: points
    val lithologyRecords = fieldPointRows.map {
        LithologyRecord(it.wptNo, it.lithology, it.colour, it.colourModifier, it.contact)
    }
    val minAltRecords = fieldPointRows.map {
        MinAltRecord(it.wptNo, it.mineral, it.weak, it.moderate, it.strong)
    }
    val structuralRecords = fieldPointRows.map {
        StructuralRecord(it.wptNo, it.structure, it.azimuth, it.dip, it.dipDirection, it.length, it.thickness)
    }
    val faultRecords = fieldPointRows.map {
        FaultRecord(it.wptNo, it.typeFault, it.faultAzimuth, it.faultDip, it.faultDipDirection, it.rake)
    }
    val sampleDescRows = fieldPointRows.map {
        SampleDescEntity(
            waypointNo = it.wptNo,
            sampleId = it.anlz,
            analysisType = it.anlzTyp,
            property = it.propBhTr,
            picNum = it.picNum,
            description = it.description
        )
    }

    CompositionLocalProvider(LocalDensity provides Density(density = baseDensity.density, fontScale = fontScale)) {
    Surface(Modifier.fillMaxSize(), color = Navy) {
        Box(Modifier.fillMaxSize()) {
        if (displayPage == "home" && !canRecordNewPoint) {
            // A named active project is required before recording a new point.
            if (!projectReminderDismissed) {
                AlertDialog(
                    onDismissRequest = { projectReminderDismissed = true },
                    title = { Text(tr("پروژه الزامی است", "Project required"), fontWeight = FontWeight.Bold) },
                    text = {
                        Text(if (hasNamedProject) tr(
                            "برای ثبت نقطه جدید، ابتدا یک پروژه ساخته‌شده را انتخاب کنید.",
                            "Select a named project before recording a new point."
                        ) else tr(
                            "برای ثبت نقطه جدید، ابتدا باید یک پروژه بسازید.",
                            "Create a project before recording a new point."
                        ))
                    },
                    confirmButton = {
                        Button(onClick = {
                            projectReminderDismissed = true
                            openProjectCreation = !hasNamedProject
                            page = "projects"
                        }) {
                            Text(if (hasNamedProject) tr("انتخاب پروژه", "Select project")
                            else tr("ساخت پروژه", "Create project"))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { projectReminderDismissed = true }) {
                            Text(tr("بعداً", "Later"))
                        }
                    }
                )
            }
        } else {
            FirstVisitTip(displayPage)
        }
        when (displayPage) {
            "about" -> AboutScreen(onBack = { page = "home" }, onGuide = { page = "guide" })
            "guide" -> GuideScreen { page = "about" }
            "settings" -> SettingsScreen(
                selectedTheme = normalizeThemeKey(selectedTheme), fontScale = fontScale,
                referenceFileNames = referenceFileNames,
                onImportReference = { key ->
                    activeReferenceKey = key
                    referencePicker.launch(arrayOf(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/vnd.ms-excel"
                    ))
                },
                onThemeChange = { selectedTheme = it; activeThemeKey = it; settingsPrefs.edit().putString("theme_mode", it).apply() },
                onFontScaleChange = { fontScale = it; settingsPrefs.edit().putFloat("font_scale", it).apply() },
                onResetData = {
                    scope.launch {
                        dao.clearAllFieldData()
                        settingsPrefs.edit()
                            .remove(POINTS_KEY)
                            .remove(LITHOLOGY_KEY)
                            .remove(MIN_ALT_KEY)
                            .remove(STRUCTURAL_KEY)
                            .remove(FAULT_KEY)
                            .remove("sample_desc_records")
                            .remove("work_date")
                            .remove("geologist")
                            .remove("profile_no")
                            .putInt(activeWptKey, 1)
                            .apply()
                        draftWaypoint = null
                        pendingLithology.clear()
                        pendingMinAlt.clear()
                        pendingStructural.clear()
                        pendingFaults.clear()
                        pendingSamples.clear()
                        selected = ""
                        page = "home"
                    }
                },
                onBack = { page = "home" }
            )
            "export" -> ExcelExportScreen(
                dao = dao,
                onBack = { page = "home" }
            )
            "license" -> LicenseScreen(
                status = licenseStatus,
                onLogin = { email, password ->
                    val result = LicenseManager.login(context, email, password)
                    licenseStatus = LicenseManager.getStatus(context)
                    if (result == null && LicenseManager.isSignedIn(context)) page = "home"
                    result
                },
                onRegister = { email, password, first, last -> LicenseManager.register(email, password, first, last) },
                onVerifyEmail = { email, code -> LicenseManager.verifyEmail(email, code) },
                onRequestReset = { email -> LicenseManager.requestReset(email) },
                onConfirmReset = { email, code, password -> LicenseManager.confirmReset(email, code, password) },
                onLogout = {
                    LicenseManager.logout(context)
                    licenseStatus = LicenseManager.getStatus(context)
                    page = "home"
                    onSignedOut()
                },
                onDeleteAccount = { password -> LicenseManager.deleteAccount(context, password) },
                onActivate = { code ->
                    val result = LicenseManager.activate(context, code)
                    licenseStatus = LicenseManager.getStatus(context)
                    result
                },
                onBack = { if (LicenseManager.isSignedIn(context)) page = "home" }
            )
            "recorded" -> RecordedPointsScreen(
                points = points, onBack = { page = "home" },
                onPointClick = { number -> selected = number; page = "point_detail" },
                onEditPoint = { number -> selected = number; page = "entry_edit" }
            )
            "point_detail" -> {
                val record = fieldPointRows.firstOrNull { it.wptNo == selected }
                if (record == null) {
                    PlaceholderScreen(tr("جزئیات نقطه"), tr("این نقطه دیگر در فهرست نقاط ثبت‌شده وجود ندارد.")) {
                        page = "recorded"
                    }
                } else {
                    UnifiedPointDetailsScreen(
                        record = record,
                        onBack = { page = "recorded" },
                        onEdit = { page = "entry_edit" },
                        onDeletePoint = {
                            scope.launch {
                                dao.deleteFieldPoint(selected)
                                dao.deleteWaypoint(selected)
                                page = "recorded"
                            }
                        }
                    )
                }
            }
            "entry" -> UnifiedPointEntryScreen(
                points = points,
                previousSampleIds = fieldPointRows.asReversed().map { it.anlz }.firstOrNull { it.isNotBlank() }?.let { listOf(it) } ?: emptyList(),
                initialRecord = null,
                onBack = { page = "home" },
                onSave = { record ->
                    check(hasActiveNamedProject()) {
                        tr("برای ثبت نقطه جدید ابتدا یک پروژه فعال انتخاب کنید.", "Select a named project before recording a new point.")
                    }
                    if (dao.hasWaypointNumber(record.wptNo.toInt())) {
                        error(tr("این شماره نقطه قبلاً ثبت شده است.", "This waypoint number is already registered."))
                    }
                    dao.insertNewFieldPoint(record)
                }
            )
            "entry_edit" -> {
                val existing = fieldPointRows.firstOrNull { it.wptNo == selected }
                if (existing == null) PlaceholderScreen(tr("ویرایش نقطه"), tr("اطلاعات نقطه پیدا نشد.")) { page = "recorded" }
                else UnifiedPointEntryScreen(
                    points = points,
                    previousSampleIds = fieldPointRows.asReversed().map { it.anlz }.firstOrNull { it.isNotBlank() }?.let { listOf(it) } ?: emptyList(),
                    initialRecord = existing,
                    onBack = { page = "recorded" },
                    onSave = { updated -> dao.upsertFieldPoint(updated.copy(id = existing.id, fid = existing.fid)) }
                )
            }
            "wp" -> WaypointScreen(
                onBack = { page = "home" },
                onSaved = { point -> draftWaypoint = point }
            )
            "fault" -> FaultScreen(
                points = collectionPoints,
                records = faultRecords + pendingFaults,
                onBack = { page = "home" },
                onSaved = { record -> pendingFaults.clear(); pendingFaults.add(record) }
            )
            "structural" -> StructuralScreen(
                points = collectionPoints,
                records = structuralRecords + pendingStructural,
                onBack = { page = "home" },
                onSaved = { record -> pendingStructural.clear(); pendingStructural.add(record) }
            )
            "minalt" -> MinAltScreen(
                points = collectionPoints,
                records = minAltRecords + pendingMinAlt,
                onBack = { page = "home" },
                onSaved = { record -> pendingMinAlt.clear(); pendingMinAlt.add(record) }
            )
            "lithology" -> LithologyScreen(
                points = collectionPoints,
                records = lithologyRecords + pendingLithology,
                onBack = { page = "home" },
                onSaved = { record -> pendingLithology.clear(); pendingLithology.add(record) }
            )
            "section" -> if (selected == "SMP & DESC") {
                SampleDescScreen(
                    pointNumbers = collectionPoints.map { it.number },
                    records = sampleDescRows + pendingSamples,
                    onAdd = { pendingSamples.clear(); pendingSamples.add(it) },
                    onBack = { page = "home" }
                )
            } else {
                PlaceholderScreen(
                    selected,
                    tr("فرم این بخش در مرحله بعد مطابق ساختار تأییدشده FIELDIX پیاده‌سازی می‌شود.")
                ) { page = "home" }
            }
            "projects" -> ProjectsScreen(
                onBack = {
                    openProjectCreation = false
                    page = "home"
                },
                startCreating = openProjectCreation
            )
            else -> HomeScreen(
                onSettings = { page = "settings" },
                onSection = {
                    when {
                        !hasActiveNamedProject() -> projectReminderDismissed = false
                        !licenseStatus.canCollect -> page = "license"
                        else -> page = "entry"
                    }
                },
                onRecorded = { page = "recorded" },
                onExport = { page = "export" },
                onAbout = { page = "about" },
                onLicense = { page = "license" },
                licenseLabel = when {
                    licenseStatus.isValid -> tr("لایسنس فعال")
                    licenseStatus.isTrial -> tr("دوره آزمایشی فعال")
                    else -> tr("فعال‌سازی لایسنس")
                },
                activeProject = ProjectStore.active(context).let { if (it.id == ProjectStore.DEFAULT_ID) tr("پروژه‌ی اصلی", "Main project") else it.name },
                projectReady = canRecordNewPoint,
                pointCount = points.size,
                onProjects = {
                    openProjectCreation = false
                    page = "projects"
                },
                draftWaypoint = draftWaypoint,
                pendingCount = pendingLithology.size + pendingMinAlt.size + pendingStructural.size + pendingFaults.size + pendingSamples.size,
                onFinalizePoint = {
                    val point = draftWaypoint
                    if (!hasActiveNamedProject()) {
                        projectReminderDismissed = false
                    } else if (point != null) scope.launch {
                        dao.savePointBundle(
                            WaypointEntity(point.number, point.date, point.geologist, point.profile, point.x, point.y, point.z),
                            pendingLithology.map { LithologyEntity(waypointNo=it.waypoint, lithology=it.lithology, colour=it.colour, colourModifier=it.colourModifier, contact=it.contact) },
                            pendingMinAlt.map { MinAltEntity(waypointNo=it.waypoint, mineralization=it.mineralization, altWeak=it.altWeak, altModerate=it.altModerate, altStrong=it.altStrong) },
                            pendingStructural.map { StructuralEntity(waypointNo=it.waypoint, structure=it.structure, azimuth=it.azimuth, dip=it.dip, dipDirection=it.dipDirection, length=it.length, thickness=it.thickness) },
                            pendingFaults.map { FaultEntity(waypointNo=it.waypoint, typeFault=it.typeFault, azimuth=it.azimuth, dip=it.dip, dipDirection=it.dipDirection, rake=it.rake) },
                            pendingSamples.toList()
                        )
                        pendingLithology.clear(); pendingMinAlt.clear(); pendingStructural.clear()
                        pendingFaults.clear(); pendingSamples.clear(); draftWaypoint = null
                    }
                }
            )
        }
        }
    }
    }
}

private fun loadPoints(context: Context): List<Waypoint> =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getStringSet(POINTS_KEY, emptySet())
        ?.mapNotNull { Waypoint.decode(it) }
        ?.sortedBy { it.number.toIntOrNull() ?: 0 }
        ?: emptyList()

private fun savePoints(context: Context, points: List<Waypoint>) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit()
        .putStringSet(POINTS_KEY, points.map { it.encode() }.toSet())
        .apply()
}

/** Rounded "back" pill with an arrow, used in every screen header. */
@Composable
private fun BackChip(onBack: () -> Unit) {
    FilledTonalButton(
        onClick = onBack,
        shape = RoundedCornerShape(50),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MineralGreen.copy(alpha = 0.16f),
            contentColor = MineralGreen
        )
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(tr("بازگشت"), fontWeight = FontWeight.Medium)
    }
}

/** Quiet grouping surface without dotted textures or decorative bands. */
@Composable
private fun GroupCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, SecondaryText.copy(alpha = 0.16f))
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun HomeTile(
    title: String, icon: ImageVector, modifier: Modifier = Modifier,
    metric: String? = null, relief: ReliefMark? = null, onClick: () -> Unit
) {
    val accent = MineralGreen
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, SecondaryText.copy(alpha = 0.16f))
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 105.dp).padding(14.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (relief != null) {
                        FieldworkReliefIcon(relief, Modifier.size(32.dp),
                            surface = androidx.compose.ui.graphics.lerp(CardSurface, accent, 0.10f))
                    } else {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(23.dp))
                    }
                }
                if (metric != null) {
                    Text(metric, color = accent, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                }
            }
            Text(title, color = LightText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HomeScreen(
    onSettings: () -> Unit,
    onSection: (String) -> Unit, onRecorded: () -> Unit, onExport: () -> Unit,
    onAbout: () -> Unit, onLicense: () -> Unit, licenseLabel: String,
    draftWaypoint: Waypoint?, pendingCount: Int, onFinalizePoint: () -> Unit,
    activeProject: String = "", projectReady: Boolean = false,
    pointCount: Int = 0, onProjects: () -> Unit = {}
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("FIELDIX", color = LightText, fontSize = 29.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                Box(Modifier.width(30.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(MineralGreen))
                Text(tr("سامانه ثبت اطلاعات صحرایی زمین‌شناسی"), color = SubtleText, fontSize = 12.sp)
            }
            FieldworkReliefIcon(ReliefMark.COMPASS, Modifier.size(42.dp), surface = Navy)
        }
        Card(
            onClick = onProjects,
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, SecondaryText.copy(alpha = 0.16f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.width(3.dp).height(34.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (projectReady) MineralGreen else SecondaryText.copy(alpha = 0.4f)))
                Column(Modifier.weight(1f)) {
                    Text(tr("پروژه فعال", "Active project"), color = SubtleText, fontSize = 12.sp)
                    Text(activeProject, color = LightText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Surface(color = MenuCardSurface, shape = RoundedCornerShape(10.dp)) {
                    Text(if (projectReady) tr("تغییر", "Change") else tr("انتخاب", "Select"),
                        color = MineralGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                }
            }
        }
        if (draftWaypoint != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MenuCardSurface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("پیش‌نویس نقطه ${draftWaypoint.number}", "Draft point ${draftWaypoint.number}"), color = MineralGreen, fontWeight = FontWeight.Bold)
                    Text(tr("$pendingCount رکورد در بخش‌های دیگر آماده ذخیره است.", "$pendingCount record(s) in other sections are ready to save."), color = MenuText, fontSize = 12.sp)
                    Button(onClick = onFinalizePoint, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("ذخیره نهایی تمام اطلاعات نقطه"))
                    }
                }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            shape = RoundedCornerShape(22.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = BorderStroke(1.dp, SecondaryText.copy(alpha = 0.16f))
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("برداشت صحرایی", "Field survey"), color = LightText, fontSize = 22.sp,
                            fontWeight = FontWeight.Bold, lineHeight = 27.sp, modifier = Modifier.weight(1f))
                        FieldworkReliefIcon(ReliefMark.HAMMER, Modifier.size(32.dp), surface = CardSurface)
                    }
                    Text(tr("ثبت و مدیریت اطلاعات زمین‌شناسی هر نقطه", "Record and manage geological data for each point."),
                        color = SecondaryText, fontSize = 12.sp, lineHeight = 18.sp)
                }
                Button(
                    onClick = { onSection("WP & CS") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MineralGreen, contentColor = OnAccent)
                ) {
                    Text(tr("شروع برداشت نقطه جدید", "Start new point"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeTile(tr("نقاط ثبت‌شده", "Recorded points"), Icons.Filled.LocationOn, Modifier.weight(1f), metric = pointCount.toString(), relief = ReliefMark.WAYPOINT, onClick = onRecorded)
            HomeTile(tr("خروجی Excel"), Icons.Filled.Download, Modifier.weight(1f), onClick = onExport)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeTile(licenseLabel, Icons.Filled.VerifiedUser, Modifier.weight(1f), relief = ReliefMark.CRYSTAL, onClick = onLicense)
            HomeTile(tr("تنظیمات", "Settings"), Icons.Filled.Settings, Modifier.weight(1f), onClick = onSettings)
        }
        TextButton(onClick = onAbout, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = SubtleText, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(tr("درباره نرم‌افزار و سازنده"), color = SubtleText, fontSize = 13.sp)
        }
    }
}

@Composable
private fun WaypointScreen(onBack: () -> Unit, onSaved: (Waypoint) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val workDate = remember { todayJalali() }
    val sameWorkDay = prefs.getString("work_date", "") == workDate
    var number by rememberSaveable {
        mutableStateOf(prefs.getInt(activeWptKey, 1).toString().padStart(3, '0'))
    }
    var date by rememberSaveable { mutableStateOf(workDate) }
    var geologist by rememberSaveable {
        mutableStateOf(if (sameWorkDay) prefs.getString("geologist", "") ?: "" else "")
    }
    var profile by rememberSaveable {
        mutableStateOf(if (sameWorkDay) prefs.getString("profile_no", "") ?: "" else "")
    }
    var x by rememberSaveable { mutableStateOf("") }
    var y by rememberSaveable { mutableStateOf("") }
    var z by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("WP & CS", color = MineralGreen, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            BackChip(onBack)
        }
        Text(tr("ثبت نقطه برداشت"), color = SubtleText, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                InputField("WPT_NO", number, { number = it }, numeric = true)
                InputField(tr("Date (شمسی)"), date, { date = it })
                InputField("Geologist", geologist, { geologist = it })
                InputField("Profile_No", profile, { profile = it })
                Spacer(Modifier.height(6.dp))
                Text(tr("مختصات UTM"), color = MineralGreen, fontWeight = FontWeight.SemiBold)
                InputField("X_UTM", x, { x = it }, numeric = true)
                InputField("Y_UTM", y, { y = it }, numeric = true)
                InputField("Z_UTM", z, { z = it }, numeric = true)
                val gpsPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { grants ->
                    if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
                        message = tr("در حال دریافت موقعیت GPS...")
                        requestCurrentGpsLocation(context) { location, error ->
                            if (location != null) {
                                val utm = toWgs84Utm(location.latitude, location.longitude)
                                x = String.format(Locale.US, "%.2f", utm.easting)
                                y = String.format(Locale.US, "%.2f", utm.northing)
                                z = String.format(Locale.US, "%.2f", location.altitude)
                                val accuracyText = location.accuracy.toInt()
                                message = tr("مختصات دریافت شد؛ UTM Zone ${utm.zone}${utm.hemisphere}، دقت افقی حدود ${accuracyText} متر. Z ارتفاع GPS است.", "Coordinates received; UTM Zone ${utm.zone}${utm.hemisphere}, horizontal accuracy about ${accuracyText} m. Z is GPS altitude.")
                            } else {
                                message = error ?: tr("دریافت موقعیت GPS ناموفق بود.")
                            }
                        }
                    } else {
                        message = tr("برای دریافت مختصات، مجوز موقعیت مکانی دقیق را فعال کنید.")
                    }
                }
                OutlinedButton(
                    onClick = {
                        val fineGranted = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (fineGranted) {
                            message = tr("در حال دریافت موقعیت GPS...")
                            requestCurrentGpsLocation(context) { location, error ->
                                if (location != null) {
                                    val utm = toWgs84Utm(location.latitude, location.longitude)
                                    x = String.format(Locale.US, "%.2f", utm.easting)
                                    y = String.format(Locale.US, "%.2f", utm.northing)
                                    z = String.format(Locale.US, "%.2f", location.altitude)
                                    message = tr("مختصات دریافت شد؛ UTM Zone ${utm.zone}${utm.hemisphere}، دقت افقی حدود ${location.accuracy.toInt()} متر. Z ارتفاع GPS است.", "Coordinates received; UTM Zone ${utm.zone}${utm.hemisphere}, horizontal accuracy about ${location.accuracy.toInt()} m. Z is GPS altitude.")
                                } else message = error ?: tr("دریافت موقعیت GPS ناموفق بود.")
                            }
                        } else {
                            gpsPermissionLauncher.launch(arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            ))
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr("دریافت مختصات GPS")) }
                if (message.isNotBlank()) {
                    Text(message, color = MineralGreen, fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        val pointNo = number.toIntOrNull()
                        if (pointNo == null || pointNo < 1) {
                            message = tr("شماره نقطه معتبر را وارد کنید.")
                        } else {
                            val point = Waypoint(
                                number.padStart(3, '0'), date.trim(), geologist.trim(),
                                profile.trim(), x.trim(), y.trim(), z.trim()
                            )
                            onSaved(point)
                            prefs.edit()
                                .putString("work_date", workDate)
                                .putString("geologist", geologist.trim())
                                .putString("profile_no", profile.trim())
                                .putInt(activeWptKey, pointNo + 1)
                                .apply()
                            number = (pointNo + 1).toString().padStart(3, '0')
                            x = ""; y = ""; z = ""
                            message = tr("اطلاعات نقطه ${point.number} آماده است؛ برای ثبت نهایی از صفحه اصلی استفاده کنید.", "Point ${point.number} data is ready; use the home screen to save it.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr("ثبت نقطه در پیش‌نویس")) }
            }
        }
        if (message.startsWith(tr("نقطه"))) {
            Text(message, color = MineralGreen, modifier = Modifier.padding(vertical = 6.dp))
        }
    }
}


@Composable
private fun LithologyScreen(
    points: List<Waypoint>,
    records: List<LithologyRecord>,
    onBack: () -> Unit,
    onSaved: (LithologyRecord) -> Unit
) {
    var waypoint by rememberSaveable { mutableStateOf(points.lastOrNull()?.number ?: "") }
    var lithology by rememberSaveable { mutableStateOf("") }
    var colour by rememberSaveable { mutableStateOf("") }
    var colourModifier by rememberSaveable { mutableStateOf("") }
    var contact by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Lithology", color = MineralGreen, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            BackChip(onBack)
        }
        Text(tr("ثبت سنگ‌شناسی و نوع تماس برای نقطه برداشت"), color = SubtleText, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        if (points.isEmpty()) {
            Text(tr("برای اتصال اطلاعات سنگ‌شناسی، ابتدا یک نقطه در بخش WP & CS ثبت کنید."), color = MineralGreen)
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                InputField("WPT_NO", waypoint, { waypoint = it }, numeric = true)
                Text(tr("اطلاعات سنگ‌شناسی"), color = MineralGreen, fontWeight = FontWeight.SemiBold)
                InputField("Lithology", lithology, { lithology = it })
                InputField("Colour", colour, { colour = it })
                InputField("Colour Modifier", colourModifier, { colourModifier = it })
                InputField("Contact", contact, { contact = it })
                Spacer(Modifier.height(6.dp))
                Text(
                    tr("ورود دستی فعال است. فهرست‌های مرجع USGS پس از بارگذاری مجدد فایل USGS.xlsx به پیشنهادهای انتخابی متصل می‌شوند."),
                    color = SecondaryText, fontSize = 11.sp
                )
                Button(
                    onClick = {
                        if (waypoint.isBlank() || points.lastOrNull()?.number != waypoint.padStart(3, '0')) {
                            message = tr("WPT_NO باید با شماره نقطه فعال یکسان باشد.")
                        } else if (listOf(lithology, colour, colourModifier, contact).all { it.isBlank() }) {
                            message = tr("حداقل یکی از فیلدهای سنگ‌شناسی را وارد کنید.")
                        } else {
                            onSaved(LithologyRecord(waypoint.padStart(3, '0'), lithology.trim(), colour.trim(), colourModifier.trim(), contact.trim()))
                            lithology = ""; colour = ""; colourModifier = ""; contact = ""
                            message = tr("اطلاعات سنگ‌شناسی نقطه ${waypoint.padStart(3, '0')} ذخیره شد.", "Lithology data for point ${waypoint.padStart(3, '0')} saved.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = points.isNotEmpty()
                ) { Text(tr("افزودن رکورد به پیش‌نویس نقطه")) }
                if (message.isNotBlank()) Text(message, color = MineralGreen, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                Text(tr("سوابق ثبت‌شده"), color = MineralGreen, fontWeight = FontWeight.SemiBold)
            }
            items(records.asReversed()) { record ->
                Card(colors = CardDefaults.cardColors(containerColor = CardSurface)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(tr("نقطه ${record.waypoint}", "Point ${record.waypoint}"), color = MineralGreen, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        if (record.lithology.isNotBlank()) Text("Lithology: ${record.lithology}", color = LightText)
                        if (record.colour.isNotBlank()) Text("Colour: ${record.colour}", color = LightText)
                        if (record.colourModifier.isNotBlank()) Text("Colour Modifier: ${record.colourModifier}", color = LightText)
                        if (record.contact.isNotBlank()) Text("Contact: ${record.contact}", color = LightText)
                    }
                }
            }
        }
    }
}




@Composable
private fun FaultScreen(
    points: List<Waypoint>,
    records: List<FaultRecord>,
    onBack: () -> Unit,
    onSaved: (FaultRecord) -> Unit
) {
    var waypoint by rememberSaveable { mutableStateOf(points.lastOrNull()?.number ?: "") }
    var typeFault by rememberSaveable { mutableStateOf("") }
    var azimuth by rememberSaveable { mutableStateOf("") }
    var dip by rememberSaveable { mutableStateOf("") }
    var dipDirection by rememberSaveable { mutableStateOf("") }
    var rake by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    fun angle(raw: String, min: Int, max: Int, width: Int): String? {
        val n = raw.trim().toIntOrNull() ?: return null
        if (n !in min..max) return null
        return n.toString().padStart(width, '0')
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Fault", color = MineralGreen, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            BackChip(onBack)
        }
        Text(tr("ثبت مشخصات گسل برای نقطه برداشت"), color = SubtleText, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        if (points.isEmpty()) Text(tr("برای ثبت اطلاعات گسل، ابتدا یک نقطه در بخش WP & CS ثبت کنید."), color = MineralGreen)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                InputField("WPT_NO", waypoint, { waypoint = it }, numeric = true)
                InputField("Type_Fault", typeFault, { typeFault = it })
                Text(tr("جهت و شیب گسل"), color = MineralGreen, fontWeight = FontWeight.SemiBold)
                InputField("Azim_Fault (000–360)", azimuth, { azimuth = it.filter { ch -> ch.isDigit() }.take(3); dipDirection = derivedDipDirection(azimuth) }, numeric = true)
                InputField("Dip_Fault (00–90)", dip, { dip = it.filter { ch -> ch.isDigit() }.take(2) }, numeric = true)
                ReadOnlyInputField(tr("Dddirection_Fault (محاسبه خودکار)"), dipDirection)
                InputField(tr("Rake (-90 تا +90)"), rake, { rake = it.filterIndexed { index, ch -> ch.isDigit() || (ch == '-' && index == 0) }.take(3) }, numeric = true)
                Text(
                    tr("Type_Fault در نسخه نهایی فقط از انواع گسل موجود در Structure-Type پیشنهاد می‌شود؛ ورود دستی فعلاً فعال است."),
                    color = SecondaryText, fontSize = 11.sp
                )
                Button(
                    onClick = {
                        val normalized = waypoint.trim().toIntOrNull()?.toString()?.padStart(3, '0')
                        val az = angle(azimuth, 0, 360, 3)
                        val dp = angle(dip, 0, 90, 2)
                        val dd = angle(dipDirection, 0, 360, 3)
                        val rk = rake.trim().toIntOrNull()
                        if (normalized == null || points.lastOrNull()?.number != normalized) {
                            message = tr("WPT_NO باید با شماره نقطه فعال یکسان باشد.")
                        } else if (typeFault.isBlank()) {
                            message = tr("نوع گسل را وارد کنید.")
                        } else if (az == null || dp == null || dd == null) {
                            message = tr("Azim_Fault و Dddirection_Fault باید 000 تا 360 و Dip_Fault باید 00 تا 90 درجه باشد.")
                        } else if (rk == null || rk !in -90..90) {
                            message = tr("Rake باید عدد صحیحی بین 90- تا 90+ درجه باشد.")
                        } else {
                            onSaved(FaultRecord(normalized, typeFault.trim(), az, dp, dd, rk.toString()))
                            typeFault = ""; azimuth = ""; dip = ""; dipDirection = ""; rake = ""
                            message = tr("اطلاعات گسل نقطه $normalized ذخیره شد.", "Fault data for point $normalized saved.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = points.isNotEmpty()
                ) { Text(tr("افزودن رکورد به پیش‌نویس نقطه")) }
                if (message.isNotBlank()) Text(message, color = MineralGreen, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                Text(tr("سوابق ثبت‌شده"), color = MineralGreen, fontWeight = FontWeight.SemiBold)
            }
            items(records.asReversed()) { record ->
                Card(colors = CardDefaults.cardColors(containerColor = CardSurface)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(tr("نقطه ${record.waypoint}", "Point ${record.waypoint}"), color = MineralGreen, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text("Type_Fault: ${record.typeFault}", color = LightText)
                        Text("Azim_Fault: ${record.azimuth}  |  Dip_Fault: ${record.dip}", color = LightText)
                        Text("Dddirection_Fault: ${record.dipDirection}  |  Rake: ${record.rake}", color = LightText)
                    }
                }
            }
        }
    }
}

@Composable
private fun StructuralScreen(
    points: List<Waypoint>,
    records: List<StructuralRecord>,
    onBack: () -> Unit,
    onSaved: (StructuralRecord) -> Unit
) {
    var waypoint by rememberSaveable { mutableStateOf(points.lastOrNull()?.number ?: "") }
    var structure by rememberSaveable { mutableStateOf("") }
    var azimuth by rememberSaveable { mutableStateOf("") }
    var dip by rememberSaveable { mutableStateOf("") }
    var dipDirection by rememberSaveable { mutableStateOf("") }
    var length by rememberSaveable { mutableStateOf("") }
    var thickness by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    fun angle(raw: String, min: Int, max: Int, width: Int): String? {
        val n = raw.trim().toIntOrNull() ?: return null
        if (n !in min..max) return null
        return n.toString().padStart(width, '0')
    }
    fun decimal(raw: String): Boolean =
        raw.isBlank() || raw.trim().replace(',', '.').toDoubleOrNull()?.let { it >= 0.0 } == true

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Structural", color = MineralGreen, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            BackChip(onBack)
        }
        Text(tr("ثبت ساختارهای زمین‌شناسی برای نقطه برداشت"), color = SubtleText, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        if (points.isEmpty()) Text(tr("برای ثبت ساختار، ابتدا یک نقطه در بخش WP & CS ثبت کنید."), color = MineralGreen)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                InputField("WPT_NO", waypoint, { waypoint = it }, numeric = true)
                InputField("Structure", structure, { structure = it })
                Text(tr("جهت و شیب"), color = MineralGreen, fontWeight = FontWeight.SemiBold)
                InputField("Azimuth (000–360)", azimuth, { azimuth = it.filter { ch -> ch.isDigit() }.take(3); dipDirection = derivedDipDirection(azimuth) }, numeric = true)
                InputField("Dip (00–90)", dip, { dip = it.filter { ch -> ch.isDigit() }.take(2) }, numeric = true)
                ReadOnlyInputField(tr("DDirection (محاسبه خودکار)"), dipDirection)
                Text(tr("ابعاد (متر)"), color = MineralGreen, fontWeight = FontWeight.SemiBold)
                InputField("Length", length, { length = it }, numeric = true)
                InputField("Thickness", thickness, { thickness = it }, numeric = true)
                Text(
                    tr("Structure از فهرست ترکیبی Structure-Type و Min Occurrence تکمیل خواهد شد؛ ورود دستی فعلاً فعال است."),
                    color = SecondaryText, fontSize = 11.sp
                )
                Button(
                    onClick = {
                        val normalized = waypoint.trim().toIntOrNull()?.toString()?.padStart(3, '0')
                        val az = angle(azimuth, 0, 360, 3)
                        val dp = angle(dip, 0, 90, 2)
                        val dd = angle(dipDirection, 0, 360, 3)
                        if (normalized == null || points.lastOrNull()?.number != normalized) {
                            message = tr("WPT_NO باید با شماره نقطه فعال یکسان باشد.")
                        } else if (structure.isBlank()) {
                            message = tr("نوع ساختار را وارد کنید.")
                        } else if (az == null || dp == null || dd == null) {
                            message = tr("Azimuth و DDirection باید 000 تا 360 و Dip باید 00 تا 90 درجه باشد.")
                        } else if (!decimal(length) || !decimal(thickness)) {
                            message = tr("Length و Thickness باید عدد غیرمنفی برحسب متر باشند.")
                        } else {
                            onSaved(StructuralRecord(
                                normalized, structure.trim(), az, dp, dd,
                                length.trim().replace(',', '.'), thickness.trim().replace(',', '.')
                            ))
                            structure = ""; azimuth = ""; dip = ""; dipDirection = ""; length = ""; thickness = ""
                            message = tr("اطلاعات ساختاری نقطه $normalized ذخیره شد.", "Structural data for point $normalized saved.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = points.isNotEmpty()
                ) { Text(tr("افزودن رکورد به پیش‌نویس نقطه")) }
                if (message.isNotBlank()) Text(message, color = MineralGreen, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                Text(tr("سوابق ثبت‌شده"), color = MineralGreen, fontWeight = FontWeight.SemiBold)
            }
            items(records.asReversed()) { record ->
                Card(colors = CardDefaults.cardColors(containerColor = CardSurface)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(tr("نقطه ${record.waypoint}", "Point ${record.waypoint}"), color = MineralGreen, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text("Structure: ${record.structure}", color = LightText)
                        Text("Azimuth: ${record.azimuth}  |  Dip: ${record.dip}  |  DDirection: ${record.dipDirection}", color = LightText)
                        if (record.length.isNotBlank()) Text("Length: ${record.length} m", color = LightText)
                        if (record.thickness.isNotBlank()) Text("Thickness: ${record.thickness} m", color = LightText)
                    }
                }
            }
        }
    }
}

@Composable
private fun MinAltScreen(
    points: List<Waypoint>,
    records: List<MinAltRecord>,
    onBack: () -> Unit,
    onSaved: (MinAltRecord) -> Unit
) {
    var waypoint by rememberSaveable { mutableStateOf(points.lastOrNull()?.number ?: "") }
    var mineralization by rememberSaveable { mutableStateOf("") }
    var altWeak by rememberSaveable { mutableStateOf("") }
    var altModerate by rememberSaveable { mutableStateOf("") }
    var altStrong by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("MIN & ALT", color = MineralGreen, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            BackChip(onBack)
        }
        Text(tr("ثبت کانی‌سازی و دگرسانی برای نقطه برداشت"), color = SubtleText, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        if (points.isEmpty()) {
            Text(tr("برای اتصال اطلاعات، ابتدا یک نقطه در بخش WP & CS ثبت کنید."), color = MineralGreen)
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                InputField("WPT_NO", waypoint, { waypoint = it }, numeric = true)
                Text(tr("کانی‌سازی"), color = MineralGreen, fontWeight = FontWeight.SemiBold)
                InputField("Mineralization", mineralization, { mineralization = it })
                Spacer(Modifier.height(4.dp))
                Text(tr("دگرسانی"), color = MineralGreen, fontWeight = FontWeight.SemiBold)
                InputField("Alt Weak", altWeak, { altWeak = it })
                InputField("Alt Moderate", altModerate, { altModerate = it })
                InputField("Alt Strong", altStrong, { altStrong = it })
                Text(
                    tr("ورود دستی فعال است؛ پیشنهادهای خودکار نام کامل و مخفف پس از اتصال فایل مرجع USGS.xlsx فعال می‌شوند."),
                    color = SecondaryText, fontSize = 11.sp
                )
                Button(
                    onClick = {
                        val normalized = waypoint.trim().toIntOrNull()?.toString()?.padStart(3, '0')
                        if (normalized == null || points.lastOrNull()?.number != normalized) {
                            message = tr("WPT_NO باید با شماره نقطه فعال یکسان باشد.")
                        } else if (listOf(mineralization, altWeak, altModerate, altStrong).all { it.isBlank() }) {
                            message = tr("حداقل یکی از فیلدهای کانی‌سازی یا دگرسانی را وارد کنید.")
                        } else {
                            onSaved(MinAltRecord(
                                normalized, mineralization.trim(), altWeak.trim(),
                                altModerate.trim(), altStrong.trim()
                            ))
                            mineralization = ""; altWeak = ""; altModerate = ""; altStrong = ""
                            message = tr("اطلاعات MIN & ALT نقطه $normalized ذخیره شد.", "MIN & ALT data for point $normalized saved.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = points.isNotEmpty()
                ) { Text(tr("افزودن رکورد به پیش‌نویس نقطه")) }
                if (message.isNotBlank()) Text(message, color = MineralGreen, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                Text(tr("سوابق ثبت‌شده"), color = MineralGreen, fontWeight = FontWeight.SemiBold)
            }
            items(records.asReversed()) { record ->
                Card(colors = CardDefaults.cardColors(containerColor = CardSurface)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(tr("نقطه ${record.waypoint}", "Point ${record.waypoint}"), color = MineralGreen, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth()) {
                            MinAltCell("Mineralisation", record.mineralization, Modifier.weight(1f))
                            MinAltCell("Alt.weak", record.altWeak, Modifier.weight(1f))
                            MinAltCell("Alt.moderate", record.altModerate, Modifier.weight(1f))
                            MinAltCell("Alt.Strong", record.altStrong, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** One column of a mineral and alteration record: a small label above its value. */
@Composable
private fun MinAltCell(label: String, value: String, modifier: Modifier) {
    Column(modifier.padding(horizontal = 4.dp)) {
        Text(label, color = SecondaryText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value.ifBlank { "—" }, color = LightText, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Seven point-entry section tabs with text labels. */
@Composable
private fun FormTabBar(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf("WP & CS", "Lithology", "MIN & ALT", "Struct.", "Fault", "SMP & DESC", "Drilling")
    // The hybrid theme contrasts a deep teal tab strip with light form cards.
    val hybrid = normalizeThemeKey(activeThemeKey) == "hybrid"
    val tabBarSurface = if (hybrid) Color(0xFF18333B) else CardSurface
    val tabLabel = if (hybrid) Color(0xFFE2F0ED) else LightText
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(14.dp)).background(tabBarSurface)
            .border(1.dp, SecondaryText.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val number = index + 1
            val isSelected = selected == number
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(9.dp))
                    .background(if (isSelected) MenuCardSurface else Color.Transparent)
                    .selectable(selected = isSelected, onClick = { onSelect(number) }),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label, color = if (isSelected) MineralGreen else tabLabel,
                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 1.dp),
                    fontSize = 9.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 11.sp
                )
                if (isSelected) {
                    Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
                        .width(16.dp).height(2.dp).clip(RoundedCornerShape(1.dp)).background(MineralGreen))
                }
            }
        }
    }
}

/** Card for the selected tab's fields. It has no toggle, since the tab bar already switches sections. */
@Composable
private fun FormPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, SecondaryText.copy(alpha = 0.16f))
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.width(3.dp).height(18.dp).clip(RoundedCornerShape(2.dp)).background(MineralGreen))
                Text(title, color = LightText, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccordionSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MineralGreen.copy(alpha = if (expanded) 0.45f else 0.14f))
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onToggle).padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, color = MineralGreen, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Icon(
                    imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MineralGreen
                )
            }
            if (expanded) {
                Spacer(Modifier.height(6.dp))
                content()
            }
        }
    }
}

private fun followingWaypointNumber(number: Int): Int =
    if (number == Int.MAX_VALUE) 1 else number + 1

private fun nextUnusedWaypointNumber(start: Int, used: Set<Int>): Int {
    var next = start.coerceAtLeast(1)
    while (next in used) next = followingWaypointNumber(next)
    return next
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnifiedPointEntryScreen(
    points: List<Waypoint>,
    previousSampleIds: List<String>,
    initialRecord: FieldPointEntity?,
    onBack: () -> Unit,
    onSave: suspend (FieldPointEntity) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val today = remember { todayJalali() }
    val usedWaypointNumbers = remember(points) { points.mapNotNull { it.number.toIntOrNull() }.toSet() }
    val suggestedNo = remember(usedWaypointNumbers) {
        val savedNext = usedWaypointNumbers.maxOrNull()?.let(::followingWaypointNumber) ?: 1
        val preferred = prefs.getInt(activeWptKey, savedNext)
        nextUnusedWaypointNumber(preferred, usedWaypointNumbers).toString().padStart(3, '0')
    }

    var wptNo by rememberSaveable { mutableStateOf(suggestedNo) }
    var manualWaypointNumber by rememberSaveable { mutableStateOf(false) }
    var date by rememberSaveable { mutableStateOf(today) }
    var geologist by rememberSaveable {
        mutableStateOf(
            prefs.getString(PREF_DEFAULT_GEOLOGIST, "").orEmpty()
                .ifBlank { prefs.getString("geologist", "").orEmpty() }
        )
    }
    var profileNo by rememberSaveable { mutableStateOf(prefs.getString("profile_no", "") ?: "") }
    var xUtm by rememberSaveable { mutableStateOf("") }
    var yUtm by rememberSaveable { mutableStateOf("") }
    var zUtm by rememberSaveable { mutableStateOf("") }

    var lithology by rememberSaveable { mutableStateOf("") }
    var colour by rememberSaveable { mutableStateOf("") }
    var colourModifier by rememberSaveable { mutableStateOf("") }
    var contact by rememberSaveable { mutableStateOf("") }

    var alteration by rememberSaveable { mutableStateOf("") }
    var weak by rememberSaveable { mutableStateOf("") }
    var moderate by rememberSaveable { mutableStateOf("") }
    var strong by rememberSaveable { mutableStateOf("") }
    var mineral by rememberSaveable { mutableStateOf("") }
    var indexMine by rememberSaveable { mutableStateOf("") }

    var structure by rememberSaveable { mutableStateOf("") }
    var azimuth by rememberSaveable { mutableStateOf("") }
    var dip by rememberSaveable { mutableStateOf("") }
    var dipDirection by rememberSaveable { mutableStateOf("") }
    var length by rememberSaveable { mutableStateOf("") }
    var thickness by rememberSaveable { mutableStateOf("") }

    var typeFault by rememberSaveable { mutableStateOf("") }
    var faultAzimuth by rememberSaveable { mutableStateOf("") }
    var faultDip by rememberSaveable { mutableStateOf("") }
    var faultDipDirection by rememberSaveable { mutableStateOf("") }
    var rake by rememberSaveable { mutableStateOf("") }

    var anlz by rememberSaveable { mutableStateOf("") }
    var anlzTyp by rememberSaveable { mutableStateOf("") }
    var propBhTr by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }

    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var propertyExpanded by remember { mutableStateOf(false) }
    var expandedSection by rememberSaveable { mutableIntStateOf(2) }
    var savedCount by remember { mutableIntStateOf(0) }
    var dipDirectionManual by rememberSaveable { mutableStateOf(false) }
    var faultDipDirectionManual by rememberSaveable { mutableStateOf(false) }
    var oldWorks by rememberSaveable { mutableStateOf(false) }
    var drillName by rememberSaveable { mutableStateOf("") }
    var drillAzimuth by rememberSaveable { mutableStateOf("") }
    var drillDip by rememberSaveable { mutableStateOf("") }
    var drillDepth by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(initialRecord) {
        initialRecord?.let { r ->
            wptNo = r.wptNo; date = r.date; geologist = r.geologist; profileNo = r.profileNo
            xUtm = r.xUtm; yUtm = r.yUtm; zUtm = r.zUtm
            lithology = r.lithology; colour = r.colour; colourModifier = r.colourModifier; contact = r.contact
            alteration = r.alteration; weak = r.weak; moderate = r.moderate; strong = r.strong; mineral = r.mineral
            indexMine = r.indexMine
            drillName = r.drillName; drillAzimuth = r.drillAzimuth; drillDip = r.drillDip; drillDepth = r.drillDepth;
            oldWorks = r.oldWorks
            structure = r.structure; azimuth = r.azimuth; dip = r.dip; dipDirection = derivedDipDirection(r.azimuth)
            length = r.length; thickness = r.thickness
            typeFault = r.typeFault; faultAzimuth = r.faultAzimuth; faultDip = r.faultDip
            faultDipDirection = derivedDipDirection(r.faultAzimuth); rake = r.rake
            anlz = r.anlz; anlzTyp = r.anlzTyp; propBhTr = r.propBhTr; description = r.description
        }
    }
    val isEditing = initialRecord != null

    LaunchedEffect(suggestedNo, isEditing) {
        if (!isEditing && !manualWaypointNumber && !saving) wptNo = suggestedNo
    }

    fun normalizeAngle(raw: String, min: Int, max: Int, width: Int): String? {
        if (raw.isBlank()) return ""
        val value = raw.trim().toIntOrNull() ?: return null
        if (value !in min..max) return null
        return value.toString().padStart(width, '0')
    }

    fun fillGps() {
        val granted = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            message = tr("برای دریافت مختصات، مجوز موقعیت مکانی دقیق را فعال کنید.")
            return
        }
        message = tr("در حال دریافت مختصات GPS...")
        requestCurrentGpsLocation(context) { location, error ->
            if (location != null) {
                val utm = toWgs84Utm(location.latitude, location.longitude)
                xUtm = String.format(Locale.US, "%.2f", utm.easting)
                yUtm = String.format(Locale.US, "%.2f", utm.northing)
                zUtm = String.format(Locale.US, "%.2f", location.altitude)
                message = tr("مختصات دریافت شد؛ UTM Zone ${utm.zone}${utm.hemisphere}، دقت افقی حدود ${location.accuracy.toInt()} متر.", "Coordinates received; UTM Zone ${utm.zone}${utm.hemisphere}, horizontal accuracy about ${location.accuracy.toInt()} m.")
            } else message = error ?: tr("دریافت موقعیت GPS ناموفق بود.")
        }
    }

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) fillGps()
        else message = tr("مجوز موقعیت مکانی صادر نشد.")
    }

    // Setting: fetch GPS automatically, only when the permission is already granted.
    fun autoGpsIfEnabled() {
        val granted = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!isEditing && granted && prefs.getBoolean(PREF_AUTO_GPS, false)) fillGps()
    }

    // Setting: keep the screen awake while a point is being recorded.
    val hostView = LocalView.current
    DisposableEffect(hostView) {
        hostView.keepScreenOn = prefs.getBoolean(PREF_KEEP_SCREEN_ON, false)
        onDispose { hostView.keepScreenOn = false }
    }
    LaunchedEffect(Unit) {
        if (xUtm.isBlank() && yUtm.isBlank()) autoGpsIfEnabled()
    }

    fun resetForNextPoint(nextNumber: Int) {
        expandedSection = 2
        manualWaypointNumber = false
        wptNo = nextNumber.toString().padStart(3, '0')
        date = todayJalali()
        xUtm = ""; yUtm = ""; zUtm = ""
        lithology = ""; colour = ""; colourModifier = ""; contact = ""
        alteration = ""; weak = ""; moderate = ""; strong = ""; mineral = ""; indexMine = ""
        structure = ""; azimuth = ""; dip = ""; dipDirection = ""; length = ""; thickness = ""
        typeFault = ""; faultAzimuth = ""; faultDip = ""; faultDipDirection = ""; rake = ""
        anlz = ""; anlzTyp = ""; propBhTr = ""; description = ""
        drillName = ""; drillAzimuth = ""; drillDip = ""; drillDepth = ""; oldWorks = false
        autoGpsIfEnabled()
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("ثبت اطلاعات نقطه"), color = MineralGreen, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("WPT_NO: $wptNo", color = MineralGreen, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(enabled = !isEditing && !saving) { expandedSection = 1 })
                Text(tr("تمام اطلاعات در یک ردیف", "All data in one row"), color = SubtleText, fontSize = 12.sp)
            }
            BackChip(onBack)
        }

        FormTabBar(selected = expandedSection, onSelect = { expandedSection = it })
        Spacer(Modifier.height(10.dp))

        val formListState = rememberLazyListState()
        // After every saved point the form opens at the lithology section, at the top of the list.
        LaunchedEffect(savedCount) {
            if (savedCount > 0) {
                expandedSection = 2
                formListState.scrollToItem(0)
            }
        }
        LazyColumn(
            state = formListState,
            modifier = Modifier
                .weight(1f)
                .pointerInput(Unit) {
                    var drag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { drag = 0f },
                        onDragCancel = { drag = 0f },
                        onDragEnd = {
                            val current = expandedSection
                            when {
                                drag < -120f && current < 7 -> expandedSection = current + 1
                                drag > 120f && current > 1 -> expandedSection = current - 1
                            }
                        }
                    ) { _, dragAmount -> drag += dragAmount }
                },
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (expandedSection == 1) item {
                FormPanel(title = tr("1. WP & CS | اطلاعات نقطه", "1. WP & CS | Point info")) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.weight(1f)) {
                                PointOutlinedField(
                                    value = wptNo,
                                    onValueChange = { input ->
                                        manualWaypointNumber = true
                                        wptNo = input.mapNotNull { it.digitToIntOrNull() }.joinToString("")
                                        message = ""
                                    },
                                    readOnly = isEditing || saving,
                                    label = "WPT_NO",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                            Box(Modifier.weight(1f)) {
                                PointInputField(tr("Date (شمسی)"), date, { date = it })
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.weight(1f)) {
                                PointInputField("Geologist", geologist, { geologist = it })
                            }
                            Box(Modifier.weight(1f)) {
                                PointInputField("Profile_No", profileNo, { profileNo = it })
                            }
                        }
                        Text(tr("مختصات UTM"), color = MineralGreen, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.weight(1f)) {
                                PointInputField("X_UTM", xUtm, { xUtm = it }, numeric = true)
                            }
                            Box(Modifier.weight(1f)) {
                                PointInputField("Y_UTM", yUtm, { yUtm = it }, numeric = true)
                            }
                            Box(Modifier.weight(1f)) {
                                PointInputField("Z_UTM", zUtm, { zUtm = it }, numeric = true)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val granted = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                if (granted) fillGps() else gpsPermissionLauncher.launch(arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                ))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(tr("دریافت مختصات GPS")) }
                    }
                }
            }
            if (expandedSection == 2) item {
                FormPanel(title = tr("2. Lithology | سنگ‌شناسی", "2. Lithology | Lithology")) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ReferenceDropdown("Lithology", lithology, { lithology = it }, FieldixReferenceData.get("rock"))
                        ReferenceDropdown("Colour", colour, { colour = it }, FieldixReferenceData.get("color"))
                        ReferenceDropdown("Colour Modifier", colourModifier, { colourModifier = it }, FieldixReferenceData.get("colorModifier"))
                        PointInputField("Contact", contact, { contact = it })
                    }
                }
            }
            if (expandedSection == 3) item {
                FormPanel(title = tr("3. MIN & ALT | کانی‌سازی و دگرسانی", "3. MIN & ALT | Minerals & alteration")) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ReferenceDropdown("Mineralisation", mineral, { mineral = it }, FieldixReferenceData.get("mineral"))
                        ReferenceDropdown("Alt.weak", weak, { weak = it }, FieldixReferenceData.get("alterationWeak"))
                        ReferenceDropdown("Alt.moderate", moderate, { moderate = it }, FieldixReferenceData.get("alterationModerate"))
                        ReferenceDropdown("Alt.Strong", strong, { strong = it }, FieldixReferenceData.get("alterationStrong"))
                    }
                }
            }
            if (expandedSection == 4) item {
                FormPanel(title = tr("4. Structural | اطلاعات ساختاری", "4. Structural | Structural data")) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ReferenceDropdown("Structur", structure, { structure = it }, FieldixReferenceData.get("structure"))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.weight(1f)) {
                                PointInputField("Azimut_lay (000–360)", azimuth, { azimuth = it.filter(Char::isDigit).take(3); if (!dipDirectionManual) dipDirection = derivedDipDirection(azimuth) }, numeric = true)
                            }
                            Box(Modifier.weight(1f)) {
                                PointInputField("Dip (00–90)", dip, { dip = it.filter(Char::isDigit).take(2) }, numeric = true)
                            }
                        }
                        DerivedDirectionField(label = "DDirection", vertical = dip.trim() == "90", value = dipDirection, manual = dipDirectionManual, onManualChange = { on -> dipDirectionManual = on; if (!on) dipDirection = derivedDipDirection(azimuth) }, onValueChange = { dipDirection = it.filter(Char::isDigit).take(3) })
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.weight(1f)) {
                                PointInputField("Length", length, { length = it }, numeric = true)
                            }
                            Box(Modifier.weight(1f)) {
                                PointInputField("Thickness", thickness, { thickness = it }, numeric = true)
                            }
                        }
                    }
                }
            }
            if (expandedSection == 5) item {
                FormPanel(title = tr("5. Fault | اطلاعات گسل", "5. Fault | Fault data")) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ReferenceDropdown("Type_Fault", typeFault, { typeFault = it }, FieldixReferenceData.get("typeFault"))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.weight(1f)) {
                                PointInputField("Azim_Fault (000–360)", faultAzimuth, { faultAzimuth = it.filter(Char::isDigit).take(3); if (!faultDipDirectionManual) faultDipDirection = derivedDipDirection(faultAzimuth) }, numeric = true)
                            }
                            Box(Modifier.weight(1f)) {
                                PointInputField("Dip_Fault (00–90)", faultDip, { faultDip = it.filter(Char::isDigit).take(2) }, numeric = true)
                            }
                        }
                        DerivedDirectionField(label = "Dddirection_Fault", vertical = faultDip.trim() == "90", value = faultDipDirection, manual = faultDipDirectionManual, onManualChange = { on -> faultDipDirectionManual = on; if (!on) faultDipDirection = derivedDipDirection(faultAzimuth) }, onValueChange = { faultDipDirection = it.filter(Char::isDigit).take(3) })
                        PointInputField(tr("Rake (-90 تا +90)"), rake, { rake = it.filterIndexed { index, ch -> ch.isDigit() || (ch == '-' && index == 0) }.take(3) }, numeric = true)
                    }
                }
            }
            if (expandedSection == 6) item {
                FormPanel(title = tr("6. SMP & DESC | نمونه و توضیحات", "6. SMP & DESC | Sample & description")) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PointInputField("Sample ID", anlz, { anlz = it })
                        if (!isEditing && previousSampleIds.isNotEmpty()) {
                            Text(tr("آخرین Sample ID ثبت‌شده"), color = SecondaryText, fontSize = 11.sp)
                            previousSampleIds.forEach { sampleSuggestion ->
                                TextButton(onClick = { anlz = sampleSuggestion }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                    Text(sampleSuggestion, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f), fontSize = 12.sp)
                                }
                            }
                        }
                        PointInputField("Anlz_Typ", anlzTyp, { anlzTyp = it })
                        ExposedDropdownMenuBox(
                            expanded = propertyExpanded,
                            onExpandedChange = { propertyExpanded = !propertyExpanded }
                        ) {
                            PointOutlinedField(
                                value = propBhTr,
                                onValueChange = {},
                                readOnly = true,
                                label = "Prop_BH/TR",
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = propertyExpanded) },
                                modifier = Modifier.menuAnchor()
                            )
                            ExposedDropdownMenu(expanded = propertyExpanded, onDismissRequest = { propertyExpanded = false }) {
                                listOf("", "BH", "TR").forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.ifBlank { tr("بدون مقدار") }) },
                                        onClick = { propBhTr = option; propertyExpanded = false }
                                    )
                                }
                            }
                        }
                        PointOutlinedField(
                            value = wptNo,
                            onValueChange = {},
                            readOnly = true,
                            label = tr("Pic_Num (هماهنگ با WPT_NO)")
                        )
                        PointOutlinedField(
                            value = description,
                            onValueChange = { description = it },
                            label = "Describe",
                            singleLine = false,
                            minLines = 3,
                            maxLines = 6
                        )
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = oldWorks, onCheckedChange = { oldWorks = it })
                            Text(tr("الد ورک (Old works)"), color = LightText)
                        }
                    }
                }
            }

            if (expandedSection == 7) item {
                FormPanel(title = tr("7. Drilling | گمانه", "7. Drilling | Drilling")) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PointInputField(tr("اسم (Name)"), drillName, { drillName = it })
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.weight(1f)) { PointInputField(tr("ازیموت (Azimuth)"), drillAzimuth, { drillAzimuth = it.filter(Char::isDigit).take(3) }, numeric = true) }
                            Box(Modifier.weight(1f)) { PointInputField(tr("شیب (Dip)"), drillDip, { drillDip = it.filter(Char::isDigit).take(2) }, numeric = true) }
                        }
                        PointInputField(tr("عمق پیشنهادی (m)"), drillDepth, { drillDepth = it }, numeric = true)
                    }
                }
            }
        }

        if (message.isNotBlank()) {
            Text(message, color = MineralGreen, fontSize = 12.sp, modifier = Modifier.padding(vertical = 5.dp))
        }
        Button(
            onClick = {
                val manualNumber = wptNo.toIntOrNull()?.takeIf { it > 0 }
                val az = normalizeAngle(azimuth, 0, 360, 3)
                val dp = normalizeAngle(dip, 0, 90, 2)
                val dd = if (dip.trim() == "90") "" else normalizeAngle(dipDirection, 0, 360, 3)
                val faz = normalizeAngle(faultAzimuth, 0, 360, 3)
                val fdp = normalizeAngle(faultDip, 0, 90, 2)
                val fdd = if (faultDip.trim() == "90") "" else normalizeAngle(faultDipDirection, 0, 360, 3)
                val rk = if (rake.isBlank()) "" else rake.toIntOrNull()?.takeIf { it in -90..90 }?.toString()
                val lenOk = length.isBlank() || length.trim().replace(',', '.').toDoubleOrNull()?.let { it >= 0 } == true
                val thickOk = thickness.isBlank() || thickness.trim().replace(',', '.').toDoubleOrNull()?.let { it >= 0 } == true

                when {
                    !isEditing && manualNumber == null -> {
                        message = tr("شماره نقطه معتبر را وارد کنید.")
                        expandedSection = 1
                    }
                    !isEditing && manualNumber != null && manualNumber in usedWaypointNumbers -> {
                        message = tr("این شماره نقطه قبلاً ثبت شده است.", "This waypoint number is already registered.")
                        expandedSection = 1
                    }
                    az == null || dp == null || dd == null || faz == null || fdp == null || fdd == null ->
                        message = tr("زاویه‌ها خارج از محدوده مجاز هستند.")
                    rake.isNotBlank() && rk == null ->
                        message = tr("Rake باید عددی بین 90- تا 90+ باشد.")
                    !lenOk || !thickOk ->
                        message = tr("Length و Thickness باید عدد غیرمنفی باشند.")
                    else -> {
                        val finalWaypointNo = if (isEditing) initialRecord!!.wptNo else manualNumber!!.toString().padStart(3, '0')
                        val record = FieldPointEntity(
                            wptNo = finalWaypointNo,
                            date = date.trim(),
                            geologist = geologist.trim(),
                            profileNo = profileNo.trim(),
                            xUtm = xUtm.trim(),
                            yUtm = yUtm.trim(),
                            zUtm = zUtm.trim(),
                            lithology = lithology.trim(),
                            colour = colour.trim(),
                            colourModifier = colourModifier.trim(),
                            contact = contact.trim(),
                            alteration = alteration.trim(),
                            weak = weak.trim(),
                            indexMine = indexMine.trim(),
                            moderate = moderate.trim(),
                            strong = strong.trim(),
                            mineral = mineral.trim(),
                            structure = structure.trim(),
                            azimuth = az ?: "",
                            dip = dp ?: "",
                            dipDirection = dd ?: "",
                            length = length.trim().replace(',', '.'),
                            thickness = thickness.trim().replace(',', '.'),
                            typeFault = typeFault.trim(),
                            faultAzimuth = faz ?: "",
                            faultDip = fdp ?: "",
                            faultDipDirection = fdd ?: "",
                            rake = rk ?: "",
                            anlz = anlz.trim(),
                            anlzTyp = anlzTyp.trim(),
                            id = initialRecord?.id ?: 0,
                            fid = initialRecord?.fid.orEmpty(),
                            propBhTr = propBhTr,
                            picNum = finalWaypointNo,
                            description = description.trim(),
                            drillName = drillName.trim(),
                            drillAzimuth = drillAzimuth.trim(),
                            drillDepth = drillDepth.trim().replace(',', '.'),
                            drillDip = drillDip.trim(),
                            oldWorks = oldWorks
                        )
                        scope.launch {
                            saving = true
                            try {
                                onSave(record)
                                if (isEditing) {
                                    message = tr("اطلاعات نقطه $wptNo با موفقیت ویرایش شد.", "Point $wptNo data was updated.")
                                    onBack()
                                } else {
                                    val savedNumber = record.wptNo.toInt()
                                    val nextNumber = nextUnusedWaypointNumber(followingWaypointNumber(savedNumber), usedWaypointNumbers + savedNumber)
                                    prefs.edit().putString("work_date", record.date)
                                        .putString("geologist", record.geologist).putString("profile_no", record.profileNo)
                                        .putInt(activeWptKey, nextNumber).apply()
                                    message = tr("نقطه ${record.wptNo} با تمام اطلاعات در یک ردیف ذخیره شد.", "Point ${record.wptNo} was saved with all data in one row.")
                                    resetForNextPoint(nextNumber)
                                    savedCount++
                                    formListState.scrollToItem(0)
                                }
                            } catch (error: Exception) {
                                message = tr("ذخیره ناموفق بود: ${error.localizedMessage ?: "خطای ناشناخته"}", "Save failed: ${error.localizedMessage ?: "Unknown error"}")
                            } finally {
                                saving = false
                            }
                        }
                    }
                }
            },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth().padding(top = 7.dp)
        ) {
            Text(if (saving) tr("در حال ذخیره...") else if (isEditing) tr("ذخیره تغییرات نقطه") else tr("ذخیره نهایی نقطه و شروع نقطه بعدی"))
        }
    }
}

private fun derivedDipDirection(rawAzimuth: String): String {
    val value = rawAzimuth.trim().toIntOrNull() ?: return ""
    if (value !in 0..360) return ""
    return ((value + 90) % 360).toString().padStart(3, '0')
}

/** Dip direction: calculated from the azimuth by default; the switch lets the geologist type a value. */
@Composable
private fun DerivedDirectionField(
    label: String,
    value: String,
    manual: Boolean,
    onManualChange: (Boolean) -> Unit,
    onValueChange: (String) -> Unit,
    vertical: Boolean = false
) {
    val editable = manual && !vertical
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        PointOutlinedField(
            value = if (vertical) "" else value,
            onValueChange = { if (editable) onValueChange(it) },
            readOnly = !editable,
            label = when {
                vertical -> "$label (Dip 90°: leave empty)"
                manual -> "$label (manual)"
                else -> "$label (auto)"
            },
            modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        if (!vertical) {
            TextButton(onClick = { onManualChange(!manual) }) {
                Text(if (manual) tr("خودکار") else tr("دستی"), color = MineralGreen, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ReadOnlyInputField(label: String, value: String) {
    OutlinedTextField(
        value = value, onValueChange = {}, readOnly = true,
        label = { Text(label) }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MineralGreen, focusedLabelColor = MineralGreen, cursorColor = MineralGreen,
            unfocusedBorderColor = SecondaryText.copy(alpha = 0.55f)
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReferenceDropdown(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    options: List<ReferenceOption>
) {
    var expanded by remember { mutableStateOf(false) }
    var manualEntry by rememberSaveable(label) { mutableStateOf(false) }
    val context = LocalContext.current
    var customVersion by remember(label) { mutableIntStateOf(0) }
    val onlyNew = remember(context) { CustomTerms.onlyNew(context) }
    val customTerms = remember(label, customVersion) { CustomTerms.list(context, label) }

    // Two leading spaces switch this field from reference search to unrestricted manual entry.
    val query = value.trim()
    val source = remember(options, customTerms, onlyNew) {
        val savedOptions = customTerms.map { ReferenceOption(it, it) }
        if (onlyNew) savedOptions else savedOptions.filterNot { saved ->
            options.any { it.name.equals(saved.name, ignoreCase = true) ||
                it.abbreviation.equals(saved.abbreviation, ignoreCase = true) }
        } + options
    }
    val suggestions = remember(source, query) {
        if (query.isBlank()) source.take(40)
        else source.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.abbreviation.contains(query, ignoreCase = true)
        }.sortedBy {
            if (it.name.startsWith(query, ignoreCase = true) ||
                it.abbreviation.startsWith(query, ignoreCase = true)) 0 else 1
        }.take(60)
    }

    val typed = query
    val typedKnown = options.any { it.abbreviation.equals(typed, ignoreCase = true) || it.name.equals(typed, ignoreCase = true) } ||
        customTerms.any { it.equals(typed, ignoreCase = true) }

    Column(Modifier.fillMaxWidth()) {
    ExposedDropdownMenuBox(
        expanded = expanded && !manualEntry,
        onExpandedChange = { if (!manualEntry) expanded = it }
    ) {
        PointOutlinedField(
            value = value,
            onValueChange = { input ->
                if (!manualEntry && input.startsWith("  ")) {
                    manualEntry = true
                    expanded = false
                    onValueChange(input.drop(2))
                } else {
                    onValueChange(input)
                    expanded = !manualEntry
                    if (manualEntry && input.isEmpty()) {
                        manualEntry = false
                    }
                }
            },
            label = label,
            trailingIcon = {
                if (!manualEntry) {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            },
            modifier = Modifier.menuAnchor()
        )
        if (!manualEntry) {
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text(tr("بدون مقدار")) },
                    onClick = { onValueChange(""); expanded = false }
                )
                suggestions.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(if (option.name == option.abbreviation) option.name else "${option.abbreviation} — ${option.name}") },
                        onClick = { onValueChange(option.abbreviation); expanded = false }
                    )
                }
                if (suggestions.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text(tr("موردی با این عبارت پیدا نشد")) },
                        onClick = {},
                        enabled = false
                    )
                }
            }
        }
    }
        if (!manualEntry && typed.isNotBlank() && !typedKnown) {
            TextButton(
                onClick = {
                    CustomTerms.add(context, label, typed)
                    customVersion++
                }
            ) { Text(tr("ذخیره «$typed» در فهرست", "Save \"$typed\" to the list"), color = MineralGreen, fontSize = 13.sp) }
        }
    }
}

@Composable
private fun CheckValue(label: String, value: String, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = value.isNotBlank(), onCheckedChange = onCheckedChange)
        Text(label, color = LightText, fontSize = 12.sp)
    }
}

/** Unified point-entry field sizing; minimum height preserves room at larger font scales. */
@Composable
private fun PointOutlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp),
        readOnly = readOnly,
        trailingIcon = trailingIcon,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        shape = RoundedCornerShape(12.dp),
        textStyle = TextStyle(fontSize = 14.sp),
        keyboardOptions = keyboardOptions,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MineralGreen,
            focusedLabelColor = MineralGreen,
            cursorColor = MineralGreen,
            unfocusedBorderColor = SecondaryText.copy(alpha = 0.35f)
        )
    )
}

@Composable
private fun PointInputField(
    label: String, value: String, onValueChange: (String) -> Unit, numeric: Boolean = false
) {
    PointOutlinedField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text
        )
    )
}

@Composable
private fun InputField(
    label: String, value: String, onValueChange: (String) -> Unit, numeric: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        textStyle = TextStyle(fontSize = 14.sp),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MineralGreen,
            focusedLabelColor = MineralGreen,
            cursorColor = MineralGreen,
            unfocusedBorderColor = SecondaryText.copy(alpha = 0.35f)
        )
    )
}

@Composable
private fun RecordedPointsScreen(
    points: List<Waypoint>,
    onBack: () -> Unit,
    onPointClick: (String) -> Unit,
    onEditPoint: (String) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val filteredPoints = remember(points, searchQuery) {
        val query = searchQuery.trim()
        if (query.isBlank()) points
        else points.filter { point ->
            point.number.contains(query, ignoreCase = true) ||
                point.profile.contains(query, ignoreCase = true)
        }
    }

    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("نقاط ثبت‌شده", "Recorded points"), color = MineralGreen, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            BackChip(onBack)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text(tr("جست‌وجو بر اساس WPT_NO یا Profile_No")) },
            placeholder = { Text(tr("شماره نقطه یا پروفیل را وارد کنید")) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    TextButton(onClick = { searchQuery = "" }) { Text(tr("پاک‌کردن")) }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = MenuText, unfocusedTextColor = MenuText,
                focusedBorderColor = MineralGreen, unfocusedBorderColor = SubtleText,
                focusedLabelColor = MineralGreen, unfocusedLabelColor = SubtleText,
                focusedPlaceholderColor = SubtleText, unfocusedPlaceholderColor = SubtleText,
                cursorColor = MineralGreen
            )
        )
        Spacer(Modifier.height(8.dp))
        Text(tr("نمایش ${filteredPoints.size} از ${points.size} نقطه", "Showing ${filteredPoints.size} of ${points.size} points"), color = SubtleText, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))

        when {
            points.isEmpty() -> Text(tr("هنوز نقطه‌ای ثبت نشده است."), color = MenuText)
            filteredPoints.isEmpty() -> Text(tr("موردی با این شماره نقطه یا پروفیل پیدا نشد."), color = MenuText)
            else -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filteredPoints, key = { it.number }) { point ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onPointClick(point.number) },
                            colors = CardDefaults.cardColors(containerColor = CardSurface),
                            shape = RoundedCornerShape(18.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            border = BorderStroke(1.dp, SecondaryText.copy(alpha = 0.16f))
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(tr("نقطه ${point.number}", "Point ${point.number}"), color = MineralGreen, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { onEditPoint(point.number) }) { Text(tr("ویرایش")) }
                                    Text(tr("مشاهده جزئیات  ›"), color = MineralGreen, fontSize = 12.sp)
                                }
                                HorizontalDivider(color = SecondaryText.copy(alpha = 0.14f))
                                Text(tr("تاریخ: ${point.date}  |  پروفیل: ${point.profile}", "Date: ${point.date}  |  Profile: ${point.profile}"), color = LightText)
                                Text(tr("زمین‌شناس: ${point.geologist}", "Geologist: ${point.geologist}"), color = SecondaryText)
                                Text("X: ${point.x}   Y: ${point.y}   Z: ${point.z}", color = SecondaryText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedPointDetailsScreen(
    record: FieldPointEntity,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDeletePoint: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("جزئیات نقطه ${record.wptNo}", "Point details ${record.wptNo}"), color = MineralGreen, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(tr("پروفیل ${record.profileNo}", "Profile ${record.profileNo}"), color = SubtleText, fontSize = 12.sp)
            }
            BackChip(onBack)
        }
        OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) { Text(tr("ویرایش اطلاعات نقطه")) }
        ConfirmDeleteButton(
            text = tr("حذف کامل نقطه"),
            title = tr("حذف نقطه ${record.wptNo}؟", "Delete point ${record.wptNo}?"),
            message = tr("تمام اطلاعات این نقطه در همان ردیف یکپارچه حذف خواهد شد."),
            onConfirm = onDeletePoint
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                DetailSection("1. WP & CS", 1) {
                    DetailLine("WPT_NO", record.wptNo)
                    DetailLine("Date", record.date)
                    DetailLine("Geologist", record.geologist)
                    DetailLine("Profile_No", record.profileNo)
                    DetailLine("X_UTM", record.xUtm)
                    DetailLine("Y_UTM", record.yUtm)
                    DetailLine("Z_UTM", record.zUtm)
                }
            }
            item {
                DetailSection("2. Lithology", if (listOf(record.lithology, record.colour, record.colourModifier, record.contact).any { it.isNotBlank() }) 1 else 0) {
                    DetailLine("Lithology", record.lithology)
                    DetailLine("Colour", record.colour)
                    DetailLine("Colour Modifier", record.colourModifier)
                    DetailLine("Contact", record.contact)
                }
            }
            item {
                DetailSection("3. MIN & ALT", if (listOf(record.mineral, record.weak, record.moderate, record.strong).any { it.isNotBlank() }) 1 else 0) {
                    DetailLine("Mineral", record.mineral)
                    DetailLine("Alt_Weak", record.weak)
                    DetailLine("Alt_Modrate", record.moderate)
                    DetailLine("Alt_Strong", record.strong)
                }
            }
            item {
                DetailSection("4. Structural", if (listOf(record.structure, record.azimuth, record.dip, record.dipDirection, record.length, record.thickness).any { it.isNotBlank() }) 1 else 0) {
                    DetailLine("Structure", record.structure)
                    DetailLine("Azimuth", record.azimuth)
                    DetailLine("Dip", record.dip)
                    DetailLine("DDirection", record.dipDirection)
                    DetailLine("Length", record.length)
                    DetailLine("Thickness", record.thickness)
                }
            }
            item {
                DetailSection("5. Fault", if (listOf(record.typeFault, record.faultAzimuth, record.faultDip, record.faultDipDirection, record.rake).any { it.isNotBlank() }) 1 else 0) {
                    DetailLine("Type_Fault", record.typeFault)
                    DetailLine("Azim_Fault", record.faultAzimuth)
                    DetailLine("Dip_Fault", record.faultDip)
                    DetailLine("Dddirection_Fault", record.faultDipDirection)
                    DetailLine("Rake", record.rake)
                }
            }
            item {
                DetailSection("6. SMP & DESC", if (listOf(record.anlz, record.anlzTyp, record.propBhTr, record.picNum, record.description).any { it.isNotBlank() }) 1 else 0) {
                    DetailLine("Sample ID", record.anlz)
                    DetailLine("Anlz_Typ", record.anlzTyp)
                    DetailLine("Prop_BH/TR", record.propBhTr)
                    DetailLine("Pic_Num", record.picNum)
                    DetailLine("Describe", record.description)
                }
            }
        }
    }
}

@Composable
private fun PointDetailsScreen(
    point: Waypoint,
    lithology: List<LithologyEntity>,
    minAlt: List<MinAltEntity>,
    structural: List<StructuralEntity>,
    faults: List<FaultEntity>,
    samples: List<SampleDescEntity>,
    onBack: () -> Unit,
    onDeletePoint: () -> Unit,
    onDeleteLithology: (Long) -> Unit,
    onDeleteMinAlt: (Long) -> Unit,
    onDeleteStructural: (Long) -> Unit,
    onDeleteFault: (Long) -> Unit,
    onDeleteSample: (Long) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("جزئیات نقطه ${point.number}", "Point details ${point.number}"), color = MineralGreen, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(tr("پروفیل ${point.profile}", "Profile ${point.profile}"), color = SubtleText, fontSize = 12.sp)
            }
            BackChip(onBack)
        }
        ConfirmDeleteButton(
            text = tr("حذف کامل نقطه"),
            title = tr("حذف نقطه ${point.number}؟", "Delete point ${point.number}?"),
            message = tr("با حذف این نقطه، تمام اطلاعات وابسته در پنج شیت دیگر نیز به‌صورت دائمی حذف می‌شوند."),
            onConfirm = onDeletePoint
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                DetailSection("1. WP & CS", 1) {
                    DetailLine("WPT_NO", point.number)
                    DetailLine("Date", point.date)
                    DetailLine("Geologist", point.geologist)
                    DetailLine("Profile_No", point.profile)
                    DetailLine("X_UTM", point.x)
                    DetailLine("Y_UTM", point.y)
                    DetailLine("Z_UTM", point.z)
                }
            }
            item {
                DetailSection("2. Lithology", lithology.size) {
                    lithology.forEach { row ->
                        DetailLine("Lithology", row.lithology)
                        DetailLine("Colour", row.colour)
                        DetailLine("Colour Modifier", row.colourModifier)
                        DetailLine("Contact", row.contact)
                        ConfirmDeleteButton(tr("حذف رکورد سنگ‌شناسی"), tr("حذف رکورد؟"), tr("فقط همین رکورد سنگ‌شناسی حذف می‌شود."), { onDeleteLithology(row.id) })
                        HorizontalDivider(color = SecondaryText.copy(alpha = 0.3f))
                    }
                }
            }
            item {
                DetailSection("3. MIN & ALT", minAlt.size) {
                    minAlt.forEach { row ->
                        DetailLine("Mineral", row.mineralization)
                        DetailLine("Alt_Weak", row.altWeak)
                        DetailLine("Alt_Modrate", row.altModerate)
                        DetailLine("Alt_Strong", row.altStrong)
                        ConfirmDeleteButton(tr("حذف رکورد MIN & ALT"), tr("حذف رکورد؟"), tr("فقط همین رکورد کانی‌سازی و دگرسانی حذف می‌شود."), { onDeleteMinAlt(row.id) })
                        HorizontalDivider(color = Color.DarkGray)
                    }
                }
            }
            item {
                DetailSection("4. Structural", structural.size) {
                    structural.forEach { row ->
                        DetailLine("Structure", row.structure)
                        DetailLine("Azimuth", row.azimuth)
                        DetailLine("Dip", row.dip)
                        DetailLine("DDirection", row.dipDirection)
                        DetailLine("Length (m)", row.length)
                        DetailLine("Thickness (m)", row.thickness)
                        ConfirmDeleteButton(tr("حذف رکورد Structural"), tr("حذف رکورد؟"), tr("فقط همین رکورد ساختاری حذف می‌شود."), { onDeleteStructural(row.id) })
                        HorizontalDivider(color = Color.DarkGray)
                    }
                }
            }
            item {
                DetailSection("5. Fault", faults.size) {
                    faults.forEach { row ->
                        DetailLine("Type_Fault", row.typeFault)
                        DetailLine("Azim_Fault", row.azimuth)
                        DetailLine("Dip_Fault", row.dip)
                        DetailLine("Dddirection_Fault", row.dipDirection)
                        DetailLine("Rake", row.rake)
                        ConfirmDeleteButton(tr("حذف رکورد Fault"), tr("حذف رکورد؟"), tr("فقط همین رکورد گسل حذف می‌شود."), { onDeleteFault(row.id) })
                        HorizontalDivider(color = Color.DarkGray)
                    }
                }
            }
            item {
                DetailSection("6. SMP & DESC", samples.size) {
                    samples.forEach { row ->
                        DetailLine("Sample ID", row.sampleId)
                        DetailLine("Anlz_Typ", row.analysisType)
                        DetailLine("Prop_BH/TR", row.property)
                        DetailLine("Pic_Num", row.picNum)
                        DetailLine("Describe", row.description)
                        ConfirmDeleteButton(tr("حذف رکورد نمونه"), tr("حذف رکورد نمونه؟"), tr("فقط همین رکورد نمونه و توضیحات آن حذف می‌شود."), { onDeleteSample(row.id) })
                        HorizontalDivider(color = Color.DarkGray)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmDeleteButton(
    text: String,
    title: String,
    message: String,
    onConfirm: () -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    TextButton(onClick = { showDialog = true }) {
        Text(text, color = Color(0xFFFF8A80), fontSize = 12.sp)
    }
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(title) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = {
                    showDialog = false
                    onConfirm()
                }) { Text(tr("حذف"), color = Color(0xFFFF8A80)) }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text(tr("انصراف")) }
            },
            containerColor = CardSurface,
            titleContentColor = LightText,
            textContentColor = LightText
        )
    }
}

@Composable
private fun DetailSection(title: String, count: Int, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = MineralGreen, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text(tr("$count رکورد", "$count records"), color = SecondaryText, fontSize = 11.sp)
            }
            if (count == 0) {
                Text(tr("برای این نقطه اطلاعاتی ثبت نشده است."), color = SecondaryText, fontSize = 12.sp)
            } else {
                content()
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    if (value.isNotBlank()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
            Text(label, color = SecondaryText, fontSize = 10.sp)
            Text(value, color = LightText, fontSize = 13.sp)
        }
    }
}

private data class UtmCoordinate(
    val easting: Double, val northing: Double, val zone: Int, val hemisphere: String
)

private fun requestCurrentGpsLocation(
    context: Context,
    onResult: (Location?, String?) -> Unit
) {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    try {
        if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            onResult(null, tr("GPS گوشی خاموش است؛ ابتدا موقعیت مکانی را روشن کنید."))
            return
        }
        if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            onResult(null, tr("مجوز موقعیت مکانی دقیق صادر نشده است."))
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            manager.getCurrentLocation(
                LocationManager.GPS_PROVIDER,
                CancellationSignal(),
                context.mainExecutor
            ) { location ->
                if (location == null) onResult(null, tr("موقعیت GPS دریافت نشد؛ در فضای باز دوباره تلاش کنید."))
                else onResult(location, null)
            }
        } else {
            @Suppress("DEPRECATION")
            manager.requestSingleUpdate(
                LocationManager.GPS_PROVIDER,
                object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        onResult(location, null)
                    }
                    @Deprecated("Deprecated by Android")
                    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) {
                        onResult(null, tr("GPS گوشی خاموش شد."))
                    }
                },
                Looper.getMainLooper()
            )
        }
    } catch (security: SecurityException) {
        onResult(null, tr("دسترسی به GPS مجاز نیست؛ مجوز موقعیت مکانی را بررسی کنید."))
    } catch (error: Exception) {
        onResult(null, tr("خطا در دریافت GPS: ${error.localizedMessage ?: "نامشخص"}", "GPS error: ${error.localizedMessage ?: "Unknown"}"))
    }
}

private fun toWgs84Utm(latitude: Double, longitude: Double): UtmCoordinate {
    val a = 6378137.0
    val eccSquared = 0.0066943799901413165
    val k0 = 0.9996
    val latRad = Math.toRadians(latitude)
    val lonRad = Math.toRadians(longitude)

    var zone = ((longitude + 180.0) / 6.0).toInt() + 1
    if (latitude in 56.0..64.0 && longitude in 3.0..12.0) zone = 32
    if (latitude in 72.0..84.0) {
        zone = when {
            longitude in 0.0..9.0 -> 31
            longitude in 9.0..21.0 -> 33
            longitude in 21.0..33.0 -> 35
            longitude in 33.0..42.0 -> 37
            else -> zone
        }
    }
    zone = zone.coerceIn(1, 60)

    val lonOrigin = (zone - 1) * 6 - 180 + 3
    val lonOriginRad = Math.toRadians(lonOrigin.toDouble())
    val eccPrimeSquared = eccSquared / (1.0 - eccSquared)
    val n = a / kotlin.math.sqrt(1.0 - eccSquared * kotlin.math.sin(latRad).let { it * it })
    val t = kotlin.math.tan(latRad).let { it * it }
    val c = eccPrimeSquared * kotlin.math.cos(latRad).let { it * it }
    val aa = kotlin.math.cos(latRad) * (lonRad - lonOriginRad)

    val m = a * (
        (1 - eccSquared / 4 - 3 * eccSquared * eccSquared / 64 - 5 * eccSquared * eccSquared * eccSquared / 256) * latRad
        - (3 * eccSquared / 8 + 3 * eccSquared * eccSquared / 32 + 45 * eccSquared * eccSquared * eccSquared / 1024) * kotlin.math.sin(2 * latRad)
        + (15 * eccSquared * eccSquared / 256 + 45 * eccSquared * eccSquared * eccSquared / 1024) * kotlin.math.sin(4 * latRad)
        - (35 * eccSquared * eccSquared * eccSquared / 3072) * kotlin.math.sin(6 * latRad)
    )

    var easting = k0 * n * (
        aa + (1 - t + c) * aa * aa * aa / 6 +
        (5 - 18 * t + t * t + 72 * c - 58 * eccPrimeSquared) * aa * aa * aa * aa * aa / 120
    ) + 500000.0

    var northing = k0 * (
        m + n * kotlin.math.tan(latRad) * (
            aa * aa / 2 +
            (5 - t + 9 * c + 4 * c * c) * aa * aa * aa * aa / 24 +
            (61 - 58 * t + t * t + 600 * c - 330 * eccPrimeSquared) * aa * aa * aa * aa * aa * aa / 720
        )
    )
    val hemisphere = if (latitude >= 0) "N" else "S"
    if (latitude < 0) northing += 10000000.0
    easting = easting.coerceAtLeast(0.0)
    return UtmCoordinate(easting, northing, zone, hemisphere)
}

internal fun todayJalali(): String {
    val c = Calendar.getInstance()
    val gy = c.get(Calendar.YEAR)
    val gm = c.get(Calendar.MONTH) + 1
    val gd = c.get(Calendar.DAY_OF_MONTH)
    val gDays = intArrayOf(0,31, if (isLeap(gy)) 29 else 28,31,30,31,30,31,31,30,31,30,31)
    var gy2 = gy - 1600
    var gm2 = gm - 1
    val gd2 = gd - 1
    var gDayNo = 365 * gy2 + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400
    for (i in 0 until gm2) gDayNo += gDays[i + 1]
    gDayNo += gd2
    var jDayNo = gDayNo - 79
    val jNp = jDayNo / 12053
    jDayNo %= 12053
    var jy = 979 + 33 * jNp + 4 * (jDayNo / 1461)
    jDayNo %= 1461
    if (jDayNo >= 366) {
        jy += (jDayNo - 1) / 365
        jDayNo = (jDayNo - 1) % 365
    }
    val jm: Int
    val jd: Int
    if (jDayNo < 186) {
        jm = 1 + jDayNo / 31
        jd = 1 + jDayNo % 31
    } else {
        jm = 7 + (jDayNo - 186) / 30
        jd = 1 + (jDayNo - 186) % 30
    }
    return "$jy/${jm.toString().padStart(2, '0')}/${jd.toString().padStart(2, '0')}"
}

private fun isLeap(year: Int): Boolean =
    year % 400 == 0 || (year % 4 == 0 && year % 100 != 0)

/** Text colour for content placed on the accent colour. */
internal val OnAccent: Color get() = if (pal().isDark) Color(0xFF15191B) else Color.White

/** Each theme has a small preview in its own palette, even before selection. */
@Composable
private fun ThemeChoiceTile(
    title: String, themeKey: String, selected: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit
) {
    val palette = THEMES.getValue(themeKey)
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.clip(shape).background(palette.card)
            .border(if (selected) 2.dp else 1.dp,
                if (selected) MineralGreen else palette.secondary.copy(alpha = 0.25f), shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(palette.accent))
            Text(title, color = palette.text, fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f))
            if (selected) Text("✓", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

@Composable
private fun ChoiceTile(title: String, accent: Color, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MenuCardSurface else CardSurface)
            .border(1.dp, if (selected) accent else SecondaryText.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(accent))
        Spacer(Modifier.width(8.dp))
        Text(
            title,
            color = if (selected) MenuText else LightText,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardSurface)
            .border(1.dp, if (expanded) MineralGreen.copy(alpha = 0.30f) else SecondaryText.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = LightText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = SecondaryText, fontSize = 12.sp)
            }
            Text(if (expanded) "▴" else "▾", color = MineralGreen, fontSize = 16.sp)
        }
        if (expanded) {
            HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = SecondaryText.copy(alpha = 0.15f))
            Column(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
        }
    }
}

@Composable
private fun SettingsScreen(
    selectedTheme: String, fontScale: Float,
    referenceFileNames: Map<String, String>, onImportReference: (String) -> Unit,
    onThemeChange: (String) -> Unit, onFontScaleChange: (Float) -> Unit,
    onResetData: () -> Unit, onBack: () -> Unit
) {
    var showResetDialog by remember { mutableStateOf(false) }
    var openAppearance by rememberSaveable { mutableStateOf(true) }
    var openDefaults by rememberSaveable { mutableStateOf(false) }
    var openLists by rememberSaveable { mutableStateOf(false) }
    var openMyTerms by rememberSaveable { mutableStateOf(false) }
    var openData by rememberSaveable { mutableStateOf(false) }
    val settingsContext = LocalContext.current
    val settingsPrefs = remember { settingsContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var defaultGeologist by remember { mutableStateOf(settingsPrefs.getString(PREF_DEFAULT_GEOLOGIST, "").orEmpty()) }
    var keepScreenOn by remember { mutableStateOf(settingsPrefs.getBoolean(PREF_KEEP_SCREEN_ON, false)) }
    var autoGps by remember { mutableStateOf(settingsPrefs.getBoolean(PREF_AUTO_GPS, false)) }
    val versionName = remember {
        runCatching { settingsContext.packageManager.getPackageInfo(settingsContext.packageName, 0).versionName }
            .getOrNull().orEmpty()
    }
    val themeOptions = listOf(
        "dark" to tr("تیره حرفه‌ای", "Professional dark"),
        "light" to tr("روشن مینیمال", "Minimal light"),
        "earth" to tr("زمین‌شناسی خاکی", "Earth geology"),
        "hybrid" to tr("ترکیبی مدرن", "Modern hybrid")
    )
    val languageOptions = listOf("fa" to tr("فارسی"), "en" to "English")

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("تنظیمات FIELDIX"), color = MineralGreen, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            BackChip(onBack)
        }

        SettingsSection(tr("ظاهر"), tr("تم، زبان و اندازه فونت"), openAppearance, { openAppearance = !openAppearance }) {
            themeOptions.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { (key, title) ->
                        ThemeChoiceTile(
                            title = title,
                            themeKey = key,
                            selected = selectedTheme == key,
                            modifier = Modifier.weight(1f),
                            onClick = { onThemeChange(key) }
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                languageOptions.forEach { (key, title) ->
                    ChoiceTile(
                        title = title,
                        accent = MineralGreen,
                        selected = activeLanguage == key,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            activeLanguage = key
                            settingsPrefs.edit().putString(PREF_LANGUAGE, key).apply()
                        }
                    )
                }
            }
            Text(tr("اندازه فعلی: ${(fontScale * 100).toInt()}٪", "Current size: ${(fontScale * 100).toInt()}%"), color = SubtleText, fontSize = 12.sp)
            Slider(value = fontScale, onValueChange = onFontScaleChange, valueRange = 0.8f..1.4f, steps = 5)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(tr("کوچک"), color = SecondaryText, fontSize = 11.sp)
                Text(tr("بزرگ"), color = SecondaryText, fontSize = 11.sp)
            }
            Text(tr("تنظیمات تم و اندازه فونت به‌صورت خودکار ذخیره می‌شوند."), color = SubtleText, fontSize = 12.sp)
        }

        SettingsSection(tr("برداشت صحرایی"), tr("زمین‌شناس پیش‌فرض و سوئیچ‌ها"), openDefaults, { openDefaults = !openDefaults }) {
            OutlinedTextField(
                value = defaultGeologist,
                onValueChange = {
                    defaultGeologist = it
                    settingsPrefs.edit().putString(PREF_DEFAULT_GEOLOGIST, it.trim()).apply()
                },
                label = { Text(tr("نام زمین‌شناس پیش‌فرض")) },
                supportingText = { Text(tr("در فرم هر نقطه جدید به‌صورت خودکار وارد می‌شود.")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("روشن ماندن صفحه"), color = LightText)
                    Text(tr("هنگام ثبت اطلاعات نقطه، صفحه خودکار خاموش نمی‌شود."), color = SecondaryText, fontSize = 12.sp)
                }
                Switch(checked = keepScreenOn, onCheckedChange = {
                    keepScreenOn = it
                    settingsPrefs.edit().putBoolean(PREF_KEEP_SCREEN_ON, it).apply()
                })
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("دریافت خودکار GPS"), color = LightText)
                    Text(tr("با باز شدن فرم نقطه جدید، مختصات خودکار دریافت می‌شود (نیازمند مجوز موقعیت مکانی)."), color = SecondaryText, fontSize = 12.sp)
                }
                Switch(checked = autoGps, onCheckedChange = {
                    autoGps = it
                    settingsPrefs.edit().putBoolean(PREF_AUTO_GPS, it).apply()
                })
            }
        }

        SettingsSection(tr("اصطلاحات من"), tr("اصطلاحاتی که خودتان اضافه کرده‌اید"), openMyTerms, { openMyTerms = !openMyTerms }) {
            CustomTermsManager()
        }
        SettingsSection(tr("فهرست‌های Excel"), tr("فایل هر فهرست جداگانه"), openLists, { openLists = !openLists }) {
            Text(
                tr("برای هر فیلد، فایل Excel مربوط به همان فهرست را جداگانه انتخاب کن. جایگزینی یک فهرست، فهرست‌های دیگر را تغییر نمی‌دهد."),
                color = SubtleText, fontSize = 12.sp
            )
            referenceListDefinitions.forEach { (key, label) ->
                GroupCard {
                    Text(tr(label), color = LightText, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (referenceFileNames[key].isNullOrBlank()) tr("فایلی برای این فهرست ثبت نشده است.") else tr("فایل ذخیره‌شده: ") + referenceFileNames[key],
                        color = SecondaryText, fontSize = 11.sp
                    )
                    OutlinedButton(
                        onClick = { onImportReference(key) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (referenceFileNames[key].isNullOrBlank()) tr("بارگذاری فایل این فهرست") else tr("جایگزینی فایل این فهرست"))
                    }
                }
            }
        }

        SettingsSection(tr("اطلاعات و بازنشانی"), tr("حذف همه داده‌های ثبت‌شده"), openData, { openData = !openData }) {
            Text(
                tr("برای شروع یک پروژه یا برداشت جدید، می‌توانید تمام اطلاعات ثبت‌شده را پاک کنید. پیش از این کار، در صورت نیاز خروجی Excel بگیرید."),
                color = SubtleText, fontSize = 12.sp
            )
            OutlinedButton(
                onClick = { showResetDialog = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE57373))
            ) {
                Text(tr("بازنشانی همه داده‌ها"))
            }
        }

        if (versionName.isNotBlank()) {
            Text(tr("FIELDIX · نسخه $versionName", "FIELDIX · version $versionName"), color = SubtleText, fontSize = 11.sp, modifier = Modifier.fillMaxWidth())
        }
    }
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(tr("تأیید بازنشانی اطلاعات")) },
            text = {
                Text(tr("تمام نقاط برداشت‌شده و اطلاعات سنگ‌شناسی، کانی‌سازی، دگرسانی، ساختاری، گسل، نمونه‌ها و توضیحات برای همیشه حذف می‌شوند. این عملیات قابل بازگشت نیست. تنظیمات ظاهری و لایسنس حفظ می‌شوند. آیا ادامه می‌دهید؟"))
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetDialog = false
                    onResetData()
                }) { Text(tr("بله، حذف همه داده‌ها"), color = Color(0xFFE57373)) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text(tr("انصراف")) }
            },
            containerColor = CardSurface,
            titleContentColor = LightText,
            textContentColor = LightText
        )
    }
}

@Composable
private fun AboutScreen(onBack: () -> Unit, onGuide: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("FIELDIX", color = MineralGreen, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text("Field Geology Data Collection System", color = SubtleText, fontSize = 12.sp)
        Spacer(Modifier.height(32.dp))
        AboutRow(tr("نوع سازنده"), tr("شخص حقیقی"))
        AboutRow(tr("نام سازنده"), "Vahid momen")
        AboutRow(tr("نام تجاری"), "FIELDIX")
        AboutRow(tr("ایمیل"), "vahidmomen70@gmail.com")
        AboutRow(tr("وب‌سایت"), tr("تعریف نشده"))
        Spacer(Modifier.weight(1f))
        Text("Designed & Developed by Vahid momen", color = SubtleText, fontSize = 12.sp)
        Text("© FIELDIX – All Rights Reserved", color = SubtleText, fontSize = 11.sp)
        Spacer(Modifier.height(20.dp))
        Button(onClick = onGuide, modifier = Modifier.fillMaxWidth()) { Text(tr("راهنمای استفاده")) }
        Spacer(Modifier.height(10.dp))
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text(tr("بازگشت")) }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = SecondaryText)
        Text(value, color = LightText, fontWeight = FontWeight.Medium)
    }
}


private data class GuideSection(val title: String, val lines: List<String>)

private val GuideSections = listOf(
    GuideSection("۱. ساخت حساب و تأیید ایمیل", listOf(
        "در صفحه‌ی ورود، بخش «ساخت حساب» را باز کنید.",
        "نام، نام خانوادگی، ایمیل و رمز (حداقل ۸ کاراکتر) را وارد کنید.",
        "کد ۶ رقمی به ایمیلتان می‌آید. این کد ۱۵ دقیقه اعتبار دارد.",
        "پس از تأیید، با همان ایمیل و رمز وارد شوید."
    )),
    GuideSection("۲. دوره‌ی آزمایشی و اشتراک", listOf(
        "هر دستگاه یک بار و ۸ روز دوره‌ی آزمایشی دارد.",
        "برای خرید اشتراک، به بات تلگرام @FildixSupportbot بروید، دکمه‌ی «خرید اشتراک» را بزنید، ایمیل حسابتان را بفرستید و پلن را انتخاب کنید.",
        "شماره‌ی حساب واریز را در بات با دکمه‌ی «اطلاعات پرداخت» ببینید.",
        "بعد از واریز، رسید را برای بات بفرستید. پس از بررسی، اشتراک فعال می‌شود."
    )),
    GuideSection("۳. ثبت یک نقطه", listOf(
        "ابتدا یک پروژه بسازید یا انتخاب کنید و سپس «شروع برداشت نقطه جدید» را بزنید.",
        "GPS گوشی را روشن کنید و «دریافت مختصات GPS» را بزنید.",
        "شماره‌ی WPT را در تب WP & CS بررسی کنید؛ در صورت نیاز آن را دستی تغییر دهید.",
        "بخش‌های مورد نیاز فرم را پر کنید و «ذخیره نهایی نقطه و شروع نقطه بعدی» را بزنید."
    )),
    GuideSection("۴. ورود دستی مقدار", listOf(
        "در فیلدهایی که فهرست مرجع دارند، دو فاصله در ابتدای متن بزنید تا ورود دستی فعال شود.",
        "برای برگشت به فهرست، کل متن فیلد را پاک کنید.",
        "در حالت دستی، مقدار با فهرست کنترل نمی‌شود، پس املا را دقیق بنویسید."
    )),
    GuideSection("۵. نقاط ثبت‌شده و خروجی", listOf(
        "«نقاط ثبت‌شده» همه‌ی نقاط ذخیره‌شده را نشان می‌دهد.",
        "«خروجی Excel» داده‌ها را به فایل Excel تبدیل می‌کند."
    )),
    GuideSection("۶. مشکلات رایج", listOf(
        "GPS کار نمی‌کند: GPS گوشی را روشن کنید، مجوز موقعیت دقیق را بدهید و کمی در فضای باز صبر کنید.",
        "ورود انجام نمی‌شود: ایمیل را تأیید کنید. اگر اشتراک تمام شده، با پشتیبانی تماس بگیرید.",
        "پیام «این دستگاه قبلاً دوره‌ی آزمایشی را استفاده کرده است»: هر دستگاه فقط یک بار آزمایشی دارد. برای ادامه، اشتراک تهیه کنید.",
        "پشتیبانی: در تلگرام به @FildixSupportbot پیام بدهید."
    ))
)

@Composable
private fun GuideScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text(tr("راهنمای استفاده"), color = MineralGreen, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            GuideSections.forEach { section ->
                Text(tr(section.title), color = MineralGreen, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                section.lines.forEach { line ->
                    Text("• " + tr(line), color = LightText, fontSize = 14.sp)
                    Spacer(Modifier.height(4.dp))
                }
                Spacer(Modifier.height(16.dp))
            }
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text(tr("بازگشت")) }
    }
}

@Composable
private fun PlaceholderScreen(title: String, detail: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Text(title, color = MineralGreen, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Text(detail, color = LightText, fontSize = 15.sp)
        Spacer(Modifier.weight(1f))
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text(tr("بازگشت")) }
    }
}

@Composable
private fun CustomTermsManager() {
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    val labels = remember(version) { CustomTerms.allLabels(context) }
    var onlyNew by remember(context) { mutableStateOf(CustomTerms.onlyNew(context)) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = onlyNew,
            onCheckedChange = {
                onlyNew = it
                CustomTerms.setOnlyNew(context, it)
            }
        )
        Column(Modifier.weight(1f)) {
            Text(tr("فقط اصطلاحات جدید", "Only new terms"), color = LightText)
            Text(
                tr("برای همه فهرست‌های انتخاب اصطلاحات اعمال می‌شود.", "Applies to all terminology dropdowns."),
                color = SecondaryText, fontSize = 12.sp
            )
        }
    }
    if (labels.isEmpty()) {
        Text(tr("هنوز اصطلاحی اضافه نشده است."), color = SubtleText, fontSize = 12.sp)
    }
    labels.forEach { label ->
        GroupCard {
            Text(label, color = LightText, fontWeight = FontWeight.SemiBold)
            CustomTerms.list(context, label).forEach { term ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(term, color = LightText, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        CustomTerms.remove(context, label, term)
                        version++
                    }) { Text(tr("حذف"), color = SecondaryText) }
                }
            }
        }
    }
}
