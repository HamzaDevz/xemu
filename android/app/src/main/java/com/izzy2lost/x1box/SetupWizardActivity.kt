package com.izzy2lost.x1box

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import android.text.format.Formatter
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.documentfile.provider.DocumentFile
import com.google.android.material.button.MaterialButton
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream

class SetupWizardActivity : AppCompatActivity() {
  companion object {
    private const val EXPECTED_MCPX_MD5 = "d49c52a4102f6df7bcf8d0617ac475ed"
    private const val KNOWN_BAD_MCPX_MD5 = "196a5f59a13382c185636e691d6c323d"
    private const val EXPECTED_MCPX_SIZE_BYTES = 512L

    /* Xbox flash/BIOS dumps are 256 KB, 512 KB or 1 MB. */
    private val VALID_FLASH_SIZE_BYTES = setOf(262144L, 524288L, 1048576L)

    /* xemu's blank, formatted hard disk (free to share), the one the Windows installer of tools/odin3 uses. */
    private const val BLANK_HDD_URL =
      "https://github.com/xemu-project/xemu-hdd-image/releases/latest/download/xbox_hdd.qcow2.zip"

    /** Ask for xemu's files even though the global core is hakuX (a game set to xemu). */
    const val EXTRA_REQUIRE_XEMU_FILES = "requireXemuFiles"

    /** Change one file from Settings: only this step's page, Done to go back. */
    const val EXTRA_EDIT_STEP = "editStep"
    /** XIII found by the device search: started by the app icon too (LauncherActivity), there is no games folder. */
    const val PREF_AUTO_GAME = "autoGamePath"
    const val STEP_MCPX = 0
    const val STEP_FLASH = 1
    const val STEP_HDD = 2
    const val STEP_GAMES_FOLDER = 3
  }

  /** The step Settings opened the wizard on, or -1 for the whole setup. */
  private var editStep = -1

  private data class FileFingerprint(
    val displayName: String,
    val sizeBytes: Long,
    val md5: String,
  )

  private val prefs by lazy { getSharedPreferences("x1box_prefs", MODE_PRIVATE) }

  private lateinit var pageMcpx: View
  private lateinit var pageFlash: View
  private lateinit var pageHdd: View
  private lateinit var pageDisc: View
  private lateinit var pages: List<View>
  private lateinit var mcpxPathText: TextView
  private lateinit var flashPathText: TextView
  private lateinit var hddPathText: TextView
  private lateinit var discPathText: TextView
  private lateinit var btnBack: MaterialButton
  private lateinit var btnNext: MaterialButton
  private lateinit var indicatorMcpx: View
  private lateinit var indicatorFlash: View
  private lateinit var indicatorHdd: View
  private lateinit var indicatorDisc: View
  private lateinit var indicators: List<View>

  private var mcpxUri: Uri? = null
  private var flashUri: Uri? = null
  private var hddUri: Uri? = null
  private var gamesFolderUri: Uri? = null
  private var mcpxPath: String? = null
  private var flashPath: String? = null
  private var hddPath: String? = null
  private var currentStep = 0
  private var isCopying = false
  /* The MCPX, flash and hard disk steps are only for xemu: with the hakuX core they can be skipped. */
  private var requireXemuFiles = true

  private val mcpxExts = setOf("bin", "rom", "img")
  private val flashExts = setOf("bin", "rom", "img")
  private val hddExts = setOf("qcow2", "img")
  private val autoGameExts = setOf("iso", "xiso", "cso", "cci", "chd")

  private val pickMcpx =
    registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        if (!isAllowedExtension(uri, mcpxExts)) {
          showExtensionError(mcpxExts)
          return@registerForActivityResult
        }
        copyValidatedCoreFileAsync(
          uri = uri,
          destName = "mcpx.bin",
          validator = ::validateSelectedMcpxFile,
        ) { path ->
          persistUriPermission(uri)
          mcpxUri = uri
          mcpxPath = path
          prefs.edit()
            .putString("mcpxUri", uri.toString())
            .putString("mcpxPath", path)
            .apply()
          Toast.makeText(this, R.string.setup_mcpx_verified, Toast.LENGTH_SHORT).show()
          updateMcpxSelection()
          updateButtons()
        }
      }
    }

  private val pickFlash =
    registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        if (!isAllowedExtension(uri, flashExts)) {
          showExtensionError(flashExts)
          return@registerForActivityResult
        }
        copyValidatedCoreFileAsync(
          uri = uri,
          destName = "flash.bin",
          validator = ::validateSelectedFlashFile,
        ) { path ->
          persistUriPermission(uri)
          flashUri = uri
          flashPath = path
          prefs.edit()
            .putString("flashUri", uri.toString())
            .putString("flashPath", path)
            .apply()
          updateFlashSelection()
          updateButtons()
        }
      }
    }

  private val pickHdd =
    registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        if (!isAllowedExtension(uri, hddExts)) {
          showExtensionError(hddExts)
          return@registerForActivityResult
        }
        persistUriPermission(uri)
        hddUri = uri
        prefs.edit().putString("hddUri", uri.toString()).apply()
        copyUriAsync(uri, "hdd.img") { path ->
          if (path != null) {
            hddPath = path
            prefs.edit().putString("hddPath", path).apply()
          } else {
            Toast.makeText(this, "Failed to copy HDD image", Toast.LENGTH_LONG).show()
          }
          updateHddSelection()
          updateButtons()
        }
      }
    }

  private val pickGamesFolder =
    registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) {
        persistUriPermission(uri)
        gamesFolderUri = uri
        prefs.edit().putString("gamesFolderUri", uri.toString()).apply()
        updateDiscSelection()
        updateButtons()
      }
    }

  private val pickEverything =
    registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) findEverything(uri)
    }

  private val allFilesAccess =
    registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
      if (hasAllFilesAccess()) searchDevice()
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    DebugLog.initialize(this)
    OrientationLocker(this).enable()

    mcpxPath = loadValidatedLocalPath("mcpxPath", "mcpxUri", ::isSavedMcpxFileValid)
    flashPath = loadValidatedLocalPath("flashPath", "flashUri", ::isSavedFlashFileValid)
    hddPath = loadLocalPath("hddPath")
    mcpxUri = prefs.getString("mcpxUri", null)?.let(Uri::parse)
    flashUri = prefs.getString("flashUri", null)?.let(Uri::parse)
    hddUri = prefs.getString("hddUri", null)?.let(Uri::parse)
    gamesFolderUri = prefs.getString("gamesFolderUri", null)?.let(Uri::parse)

    requireXemuFiles = intent.getBooleanExtra(EXTRA_REQUIRE_XEMU_FILES, false) ||
      HakuxLaunch.globalCore(prefs) == HakuxLaunch.CORE_XEMU
    val coreReady =
      !requireXemuFiles || isFileReady(mcpxPath) && isFileReady(flashPath) && isFileReady(hddPath)
    val gamesFolderReady = hasGamesFolderReady()
    editStep = intent.getIntExtra(EXTRA_EDIT_STEP, -1)
    if (editStep < 0 && prefs.getBoolean("setup_complete", false) && coreReady && gamesFolderReady) {
      goToLibrary()
      return
    }

    setContentView(R.layout.activity_setup_wizard)
    LibraryUi.applyTheme(this)
    EdgeToEdgeHelper.enable(this)
    EdgeToEdgeHelper.applySystemBarPadding(findViewById(R.id.setup_scroll))

    val setupRoot: View = findViewById(R.id.setup_root)
    val setupCard: View = findViewById(R.id.setup_card)
    setupRoot.post {
      val target = (setupRoot.height * 0.92f).toInt()
      if (target > 0) {
        setupCard.minimumHeight = target
      }
    }

    if (!requireXemuFiles) {
      findViewById<TextView>(R.id.setup_subtitle).setText(R.string.setup_subtitle_hakux)
    }

    pageMcpx = findViewById(R.id.page_mcpx)
    pageFlash = findViewById(R.id.page_flash)
    pageHdd = findViewById(R.id.page_hdd)
    pageDisc = findViewById(R.id.page_disc)
    pages = listOf(pageMcpx, pageFlash, pageHdd, pageDisc)
    mcpxPathText = findViewById(R.id.mcpx_path_text)
    flashPathText = findViewById(R.id.flash_path_text)
    hddPathText = findViewById(R.id.hdd_path_text)
    discPathText = findViewById(R.id.disc_path_text)
    btnBack = findViewById(R.id.btn_wizard_back)
    btnNext = findViewById(R.id.btn_wizard_next)
    indicatorMcpx = findViewById(R.id.step_indicator_mcpx)
    indicatorFlash = findViewById(R.id.step_indicator_flash)
    indicatorHdd = findViewById(R.id.step_indicator_hdd)
    indicatorDisc = findViewById(R.id.step_indicator_disc)
    indicators = listOf(indicatorMcpx, indicatorFlash, indicatorHdd, indicatorDisc)

    val btnPickMcpx: MaterialButton = findViewById(R.id.btn_pick_mcpx)
    val btnPickFlash: MaterialButton = findViewById(R.id.btn_pick_flash)
    val btnPickHdd: MaterialButton = findViewById(R.id.btn_pick_hdd)
    val btnPickDisc: MaterialButton = findViewById(R.id.btn_pick_disc)

    findViewById<MaterialButton>(R.id.btn_find_all).setOnClickListener { pickEverything.launch(gamesFolderUri) }
    btnPickMcpx.setOnClickListener { pickMcpx.launch(arrayOf("application/octet-stream")) }
    btnPickFlash.setOnClickListener { pickFlash.launch(arrayOf("application/octet-stream")) }
    btnPickHdd.setOnClickListener { pickHdd.launch(arrayOf("application/x-qcow2", "application/octet-stream")) }
    btnPickDisc.setOnClickListener { pickGamesFolder.launch(gamesFolderUri) }

    btnBack.setOnClickListener { showStep(currentStep - 1) }
    btnNext.setOnClickListener {
      if (editStep >= 0) {
        finish()
      } else if (currentStep < pages.size - 1) {
        showStep(currentStep + 1)
      } else {
        finishSetup()
      }
    }

    onBackPressedDispatcher.addCallback(
      this,
      object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
          if (currentStep > 0 && editStep < 0) {
            showStep(currentStep - 1)
          } else {
            finish()
          }
        }
      }
    )

    updateMcpxSelection()
    updateFlashSelection()
    updateHddSelection()
    updateDiscSelection()

    if (editStep >= 0) {
      indicators.forEach { it.visibility = View.GONE }
      showStep(editStep)
      return
    }
    val startStep = if (coreReady && !gamesFolderReady) pages.size - 1 else 0
    showStep(startStep)
    if (savedInstanceState == null && !coreReady && !gamesFolderReady) startAutoSetup()
  }

  /** Only a build that declares it (odin3) may read the whole storage; the others keep the folder picker. */
  private fun canAskAllFilesAccess(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && runCatching {
      @Suppress("DEPRECATION")
      packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS).requestedPermissions
        ?.contains(android.Manifest.permission.MANAGE_EXTERNAL_STORAGE) == true
    }.getOrDefault(false)

  private fun hasAllFilesAccess() =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()

  /**
   * A first launch sets itself up: with the one permission Android asks for, the player's MCPX, BIOS and XIII
   * are found wherever they were downloaded and XIII starts. Refused or not found, the wizard stays as it is.
   */
  private fun startAutoSetup() {
    if (!canAskAllFilesAccess()) return
    if (hasAllFilesAccess()) {
      searchDevice()
      return
    }
    Toast.makeText(this, R.string.setup_all_files_why, Toast.LENGTH_LONG).show()
    runCatching {
      allFilesAccess.launch(
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))
      )
    }
  }

  /** Every storage's own folders (Download, Documents, WhatsApp's documents under Android/media), six deep. */
  private fun searchDevice() {
    if (isCopying) return
    val roots = (getExternalFilesDirs(null).mapNotNull { dir -> dir?.absolutePath?.substringBefore("/Android/data/") } +
      Environment.getExternalStorageDirectory().absolutePath).distinct().map(::File)
    useFoundFiles(fromDevice = true) {
      val out = mutableListOf<FoundFile>()
      fun walk(dir: File, depth: Int) {
        for (file in dir.listFiles() ?: return) {
          when {
            file.name.startsWith(".") -> Unit
            file.isDirectory -> if (depth < 6 && !(depth == 0 && file.name == "Android")) walk(file, depth + 1)
            else -> out += FoundFile(Uri.fromFile(file), file.name, file.length())
          }
        }
      }
      roots.forEach { root ->
        walk(root, 0)
        File(root, "Android/media").takeIf { it.isDirectory }?.let { walk(it, 2) }
      }
      out
    }
  }

  private fun showStep(step: Int) {
    val lastIndex = (pages.size - 1).coerceAtLeast(0)
    currentStep = step.coerceIn(0, lastIndex)
    pages.forEachIndexed { index, view ->
      view.visibility = if (currentStep == index) View.VISIBLE else View.GONE
    }
    indicators.forEachIndexed { index, view ->
      view.setBackgroundResource(
        when {
          currentStep == index -> R.drawable.setup_wizard_indicator_active
          index < currentStep -> R.drawable.setup_wizard_indicator_complete
          else -> R.drawable.setup_wizard_indicator_inactive
        }
      )
    }

    updateButtons()
  }

  private fun updateButtons() {
    if (editStep >= 0) {
      btnBack.visibility = View.INVISIBLE
      btnNext.text = getString(R.string.setup_done)
      btnNext.isEnabled = !isCopying
      return
    }
    btnBack.visibility = if (currentStep == 0) View.INVISIBLE else View.VISIBLE
    val stepFile = when (currentStep) {
      0 -> mcpxPath
      1 -> flashPath
      2 -> hddPath
      else -> null
    }
    val skipping = currentStep < pages.size - 1 && !isFileReady(stepFile)
    btnNext.text = getString(
      when {
        currentStep == pages.size - 1 -> R.string.setup_finish
        skipping && !requireXemuFiles -> R.string.setup_skip
        else -> R.string.setup_next
      }
    )
    if (isCopying) {
      btnNext.isEnabled = false
      btnBack.isEnabled = false
      return
    }
    btnBack.isEnabled = true
    btnNext.isEnabled =
      when (currentStep) {
        pages.size - 1 -> hasGamesFolderReady()
        else -> !skipping || !requireXemuFiles
      }
  }

  private fun updateMcpxSelection() {
    val value = mcpxPath ?: mcpxUri?.toString() ?: getString(R.string.setup_not_set)
    mcpxPathText.text = getString(R.string.setup_mcpx_value, value)
  }

  private fun updateFlashSelection() {
    val value = flashPath ?: flashUri?.toString() ?: getString(R.string.setup_not_set)
    flashPathText.text = getString(R.string.setup_flash_value, value)
  }

  private fun updateHddSelection() {
    val value = hddPath ?: hddUri?.toString() ?: getString(R.string.setup_not_set)
    hddPathText.text = getString(R.string.setup_hdd_value, value)
  }

  private fun updateDiscSelection() {
    val value = gamesFolderUri?.let { formatTreeLabel(it) } ?: getString(R.string.setup_not_set)
    discPathText.text = getString(R.string.setup_disc_value, value)
  }


  private fun finishSetup() {
    prefs.edit()
      .putBoolean("setup_complete", true)
      .putBoolean("skip_game_picker", false)
      .apply()
    goToLibrary()
  }

  /** Through LauncherActivity, as a frontend opens a game: XIII's own settings (the relay) come with it. */
  private fun startAutoGame(iso: File) {
    prefs.edit()
      .putBoolean("setup_complete", true)
      .putBoolean("skip_game_picker", false)
      .putString(PREF_AUTO_GAME, iso.absolutePath)
      .commit()
    startActivity(Intent(Intent.ACTION_VIEW, Uri.fromFile(iso), this, LauncherActivity::class.java))
    finish()
  }

  private fun goToLibrary() {
    startActivity(Intent(this, GameLibraryActivity::class.java))
    finish()
  }

  private fun persistUriPermission(uri: Uri) {
    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    try {
      contentResolver.takePersistableUriPermission(uri, flags)
    } catch (_: SecurityException) {
    }
  }

  private fun loadLocalPath(key: String): String? {
    val path = prefs.getString(key, null) ?: return null
    if (!File(path).isFile) {
      prefs.edit().remove(key).apply()
      return null
    }
    return path
  }

  private fun loadValidatedLocalPath(
    pathKey: String,
    uriKey: String,
    validator: (File) -> Boolean,
  ): String? {
    val path = loadLocalPath(pathKey) ?: return null
    val file = File(path)
    if (validator(file)) {
      return path
    }
    prefs.edit()
      .remove(pathKey)
      .remove(uriKey)
      .apply()
    return null
  }

  private fun isFileReady(path: String?): Boolean {
    return path != null && File(path).isFile
  }

  private fun hasGamesFolderReady(): Boolean {
    val uri = gamesFolderUri ?: return false
    if (!hasPersistedReadPermission(uri)) {
      return false
    }
    val root = DocumentFile.fromTreeUri(this, uri) ?: return false
    return root.exists() && root.isDirectory
  }

  private fun hasPersistedReadPermission(uri: Uri): Boolean {
    return contentResolver.persistedUriPermissions.any { perm ->
      perm.uri == uri && perm.isReadPermission
    }
  }

  private fun formatTreeLabel(uri: Uri): String {
    val name = DocumentFile.fromTreeUri(this, uri)?.name
    if (!name.isNullOrBlank()) {
      return name
    }
    return uri.toString()
  }

  private fun copyUriAsync(uri: Uri, destName: String, onDone: (String?) -> Unit) {
    if (isCopying) return
    isCopying = true
    updateButtons()
    Toast.makeText(this, "Copying file...", Toast.LENGTH_SHORT).show()
    Thread {
      val path = copyUriToAppStorage(uri, destName)
      runOnUiThread {
        isCopying = false
        onDone(path)
      }
    }.start()
  }

  private fun copyUriToAppStorage(uri: Uri, destName: String): String? {
    val base = getExternalFilesDir(null) ?: filesDir
    val dir = File(base, "x1box")
    if (!dir.exists() && !dir.mkdirs()) {
      DebugLog.e("xemu-android") { "Failed to create ${dir.absolutePath}" }
      return null
    }
    val target = File(dir, destName)
    return try {
      contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(target).use { output ->
          input.copyTo(output)
        }
      } ?: return null
      target.absolutePath
    } catch (e: IOException) {
      DebugLog.e("xemu-android", e) { "Copy failed for $destName" }
      null
    }
  }

  private class FoundFile(val uri: Uri, val name: String, val size: Long) {
    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
  }

  /**
   * One folder holding the player's own files: MCPX, BIOS and games, maybe a hard disk image. Everything is
   * set from it, a blank hard disk is downloaded when it holds none, and setup finishes by itself; what is
   * missing is said and its step shown.
   */
  private fun findEverything(tree: Uri) {
    if (isCopying) return
    persistUriPermission(tree)
    gamesFolderUri = tree
    prefs.edit().putString("gamesFolderUri", tree.toString()).apply()
    updateDiscSelection()
    useFoundFiles(fromDevice = false) { listTree(tree) }
  }

  /**
   * Sets up from the files [list] gives. Those of the device search are read through their path: no URI is kept
   * for them, a hard disk image is never taken from the whole storage (a blank one is downloaded), and the XIII
   * found starts at once.
   */
  private fun useFoundFiles(fromDevice: Boolean, list: () -> List<FoundFile>) {
    isCopying = true
    updateButtons()
    Toast.makeText(this, R.string.setup_find_all_searching, Toast.LENGTH_SHORT).show()
    Thread {
      val files = list()
      fun valid(file: FoundFile, validator: (FileFingerprint) -> String?) =
        readFingerprint(file.uri)?.let { validator(it) == null } == true
      val mcpx = files.firstOrNull {
        it.ext in mcpxExts && it.size == EXPECTED_MCPX_SIZE_BYTES && valid(it, ::validateSelectedMcpxFile)
      }
      val flash = files.firstOrNull {
        it.ext in flashExts && it.size in VALID_FLASH_SIZE_BYTES && valid(it, ::validateSelectedFlashFile)
      }
      val hdd = if (fromDevice) null else files.filter { it.ext in hddExts && it.size > 8L * 1024 * 1024 }.maxByOrNull { it.size }
      val game = if (!fromDevice) null else files.filter {
        it.ext in autoGameExts && PerGameSettingsManager.isXiii(it.name)
      }.maxByOrNull { it.size }?.uri?.path?.let(::File)
      val mcpxOut = mcpx?.let { copyUriToAppStorage(it.uri, "mcpx.bin") }
      val flashOut = flash?.let { copyUriToAppStorage(it.uri, "flash.bin") }
      val hddOut = when {
        isFileReady(hddPath) -> hddPath
        hdd != null -> copyUriToAppStorage(hdd.uri, "hdd.img")
        else -> downloadBlankHdd()
      }
      runOnUiThread {
        isCopying = false
        val edit = prefs.edit()
        if (mcpx != null && mcpxOut != null) {
          mcpxPath = mcpxOut
          edit.putString("mcpxPath", mcpxOut)
          if (!fromDevice) {
            mcpxUri = mcpx.uri
            edit.putString("mcpxUri", mcpx.uri.toString())
          }
        }
        if (flash != null && flashOut != null) {
          flashPath = flashOut
          edit.putString("flashPath", flashOut)
          if (!fromDevice) {
            flashUri = flash.uri
            edit.putString("flashUri", flash.uri.toString())
          }
        }
        if (hddOut != null) {
          hddPath = hddOut
          edit.putString("hddPath", hddOut)
        }
        edit.apply()
        updateMcpxSelection()
        updateFlashSelection()
        updateHddSelection()
        val steps = listOf("MCPX" to mcpxPath, "BIOS" to flashPath, "hard disk" to hddPath)
        val missing = if (requireXemuFiles) steps.filter { !isFileReady(it.second) } else emptyList()
        if (missing.isEmpty() && game != null) {
          startAutoGame(game)
        } else if (missing.isEmpty() && hasGamesFolderReady()) {
          finishSetup()
        } else {
          if (missing.isNotEmpty()) {
            Toast.makeText(
              this,
              getString(
                if (fromDevice) R.string.setup_auto_missing else R.string.setup_find_all_missing,
                missing.joinToString { it.first },
              ),
              Toast.LENGTH_LONG,
            ).show()
          }
          showStep(if (missing.isEmpty()) pages.size - 1 else steps.indexOf(missing.first()))
        }
      }
    }.start()
  }

  /** The files of a picked folder, three folders deep. */
  private fun listTree(tree: Uri): List<FoundFile> {
    val out = mutableListOf<FoundFile>()
    val columns = arrayOf(
      DocumentsContract.Document.COLUMN_DOCUMENT_ID,
      DocumentsContract.Document.COLUMN_DISPLAY_NAME,
      DocumentsContract.Document.COLUMN_MIME_TYPE,
      DocumentsContract.Document.COLUMN_SIZE,
    )
    fun walk(docId: String, depth: Int) {
      val dirs = mutableListOf<String>()
      val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
      contentResolver.query(children, columns, null, null, null)?.use { c ->
        while (c.moveToNext()) {
          val id = c.getString(0) ?: continue
          if (c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) {
            dirs += id
          } else {
            val size = if (c.isNull(3)) -1L else c.getLong(3)
            out += FoundFile(DocumentsContract.buildDocumentUriUsingTree(tree, id), c.getString(1).orEmpty(), size)
          }
        }
      }
      if (depth < 3) dirs.forEach { walk(it, depth + 1) }
    }
    try {
      walk(DocumentsContract.getTreeDocumentId(tree), 0)
    } catch (e: Exception) {
      DebugLog.e("xemu-android", e) { "Failed to list $tree" }
    }
    return out
  }

  private fun downloadBlankHdd(): String? {
    val dir = File(getExternalFilesDir(null) ?: filesDir, "x1box")
    if (!dir.exists() && !dir.mkdirs()) return null
    val target = File(dir, "hdd.img")
    val part = File(dir, "hdd.img.part")
    return try {
      val connection = URL(BLANK_HDD_URL).openConnection() as HttpURLConnection
      connection.connectTimeout = 15_000
      connection.readTimeout = 30_000
      connection.inputStream.use { raw ->
        ZipInputStream(raw.buffered()).use { zip ->
          var entry = zip.nextEntry
          while (entry != null && (entry.isDirectory || !entry.name.endsWith(".qcow2", ignoreCase = true))) {
            entry = zip.nextEntry
          }
          if (entry == null) return null
          FileOutputStream(part).use { zip.copyTo(it) }
        }
      }
      if (part.renameTo(target)) target.absolutePath else null
    } catch (e: IOException) {
      DebugLog.e("xemu-android", e) { "Blank hard disk download failed" }
      null
    } finally {
      part.delete()
    }
  }

  private fun copyValidatedCoreFileAsync(
    uri: Uri,
    destName: String,
    validator: (FileFingerprint) -> String?,
    onSuccess: (String) -> Unit,
  ) {
    if (isCopying) return
    isCopying = true
    updateButtons()
    Toast.makeText(this, R.string.setup_validating_file, Toast.LENGTH_SHORT).show()
    Thread {
      val fingerprint = readFingerprint(uri)
      val validationError = if (fingerprint != null) {
        validator(fingerprint)
      } else {
        getString(R.string.setup_file_validation_failed)
      }
      val copiedPath = if (fingerprint != null && validationError == null) {
        copyUriToAppStorage(uri, destName)
      } else {
        null
      }

      runOnUiThread {
        isCopying = false
        when {
          fingerprint == null -> {
            Toast.makeText(this, R.string.setup_file_validation_failed, Toast.LENGTH_LONG).show()
          }
          validationError != null -> {
            Toast.makeText(this, validationError, Toast.LENGTH_LONG).show()
          }
          copiedPath != null -> {
            onSuccess(copiedPath)
            return@runOnUiThread
          }
          destName == "mcpx.bin" -> {
            Toast.makeText(this, R.string.setup_mcpx_copy_failed, Toast.LENGTH_LONG).show()
          }
          else -> {
            Toast.makeText(this, R.string.setup_flash_copy_failed, Toast.LENGTH_LONG).show()
          }
        }
        updateMcpxSelection()
        updateFlashSelection()
        updateButtons()
      }
    }.start()
  }

  private fun validateSelectedMcpxFile(fingerprint: FileFingerprint): String? {
    if (fingerprint.md5 == EXPECTED_MCPX_MD5) {
      return null
    }
    if (fingerprint.md5 == KNOWN_BAD_MCPX_MD5) {
      return getString(R.string.setup_mcpx_invalid_bad_dump, EXPECTED_MCPX_MD5)
    }

    val sizeLabel = Formatter.formatShortFileSize(this, fingerprint.sizeBytes)
    return if (fingerprint.sizeBytes != EXPECTED_MCPX_SIZE_BYTES) {
      getString(
        R.string.setup_mcpx_invalid_size,
        fingerprint.displayName,
        sizeLabel,
        EXPECTED_MCPX_MD5,
      )
    } else {
      getString(
        R.string.setup_mcpx_invalid_hash,
        fingerprint.displayName,
        fingerprint.md5,
        EXPECTED_MCPX_MD5,
      )
    }
  }

  private fun validateSelectedFlashFile(fingerprint: FileFingerprint): String? {
    if (fingerprint.sizeBytes == EXPECTED_MCPX_SIZE_BYTES ||
      fingerprint.md5 == EXPECTED_MCPX_MD5 ||
      fingerprint.md5 == KNOWN_BAD_MCPX_MD5
    ) {
      return getString(R.string.setup_flash_invalid_mcpx, fingerprint.displayName)
    }
    // A real flash image is 256 KB, 512 KB or 1 MB. Without this check any
    // .bin sails through -- users have picked their 256-byte eeprom.bin here,
    // which boots to a black screen with no error because the MCPX ROM jumps
    // straight into garbage.
    if (fingerprint.sizeBytes !in VALID_FLASH_SIZE_BYTES) {
      return getString(
        R.string.setup_flash_invalid_size,
        fingerprint.displayName,
        Formatter.formatShortFileSize(this, fingerprint.sizeBytes),
      )
    }
    return null
  }

  private fun isSavedMcpxFileValid(file: File): Boolean {
    val fingerprint = readFingerprint(file) ?: return false
    return validateSelectedMcpxFile(fingerprint) == null
  }

  private fun isSavedFlashFileValid(file: File): Boolean {
    val fingerprint = readFingerprint(file) ?: return false
    return validateSelectedFlashFile(fingerprint) == null
  }

  private fun readFingerprint(uri: Uri): FileFingerprint? {
    val displayName = queryDisplayName(uri)
    return try {
      contentResolver.openInputStream(uri)?.use { input ->
        buildFingerprint(displayName) { digest ->
          val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
          var total = 0L
          while (true) {
            val read = input.read(buffer)
            if (read < 0) {
              break
            }
            if (read == 0) {
              continue
            }
            digest.update(buffer, 0, read)
            total += read.toLong()
          }
          total
        }
      }
    } catch (_: IOException) {
      null
    }
  }

  private fun readFingerprint(file: File): FileFingerprint? {
    return try {
      file.inputStream().use { input ->
        buildFingerprint(file.name) { digest ->
          val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
          var total = 0L
          while (true) {
            val read = input.read(buffer)
            if (read < 0) {
              break
            }
            if (read == 0) {
              continue
            }
            digest.update(buffer, 0, read)
            total += read.toLong()
          }
          total
        }
      }
    } catch (_: IOException) {
      null
    }
  }

  private fun buildFingerprint(
    displayName: String?,
    reader: (MessageDigest) -> Long,
  ): FileFingerprint {
    val digest = MessageDigest.getInstance("MD5")
    val sizeBytes = reader(digest)
    val md5 = digest.digest().joinToString(separator = "") { byte ->
      String.format(Locale.US, "%02x", byte.toInt() and 0xFF)
    }
    return FileFingerprint(
      displayName = displayName ?: getString(R.string.setup_selected_file_fallback_name),
      sizeBytes = sizeBytes,
      md5 = md5,
    )
  }

  private fun queryDisplayName(uri: Uri): String? {
    return contentResolver.query(uri, null, null, null, null)?.use { cursor ->
      val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
      if (nameIndex >= 0 && cursor.moveToFirst()) {
        cursor.getString(nameIndex)
      } else {
        null
      }
    } ?: uri.lastPathSegment
  }

  private fun isAllowedExtension(uri: Uri, allowed: Set<String>): Boolean {
    return isAllowedFile(uri, allowed, emptySet())
  }

  private fun isAllowedFile(uri: Uri, allowedExts: Set<String>, allowedMimes: Set<String>): Boolean {
    val name = contentResolver.query(uri, null, null, null, null)?.use { cursor ->
      val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
      if (nameIndex >= 0 && cursor.moveToFirst()) cursor.getString(nameIndex) else null
    } ?: uri.lastPathSegment
    val lowerName = name?.lowercase().orEmpty()
    if (lowerName.endsWith(".xiso.iso")) return true
    val ext = lowerName.substringAfterLast('.', "")
    if (ext.isNotEmpty() && allowedExts.contains(ext)) return true
    val mime = contentResolver.getType(uri)?.lowercase()
    if (mime != null) {
      if (allowedMimes.contains(mime)) return true
      if (mime.startsWith("application/x-iso")) return true
    }
    return false
  }

  private fun showExtensionError(allowed: Set<String>) {
    val pretty = allowed.sorted().joinToString(separator = ", ") { ".$it" }
    Toast.makeText(this, "Please pick a file with one of: $pretty", Toast.LENGTH_LONG).show()
  }
}
