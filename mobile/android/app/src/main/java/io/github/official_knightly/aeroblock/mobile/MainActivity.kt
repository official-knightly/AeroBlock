package io.github.official_knightly.aeroblock.mobile

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

class MainActivity : Activity() {
    private val pickMod = 4101
    private val pickFolder = 4102
    private val pojavPackage = "net.kdt.pojavlaunch"
    private var modsTree: Uri? = null
    private lateinit var status: TextView
    private lateinit var modList: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        modsTree = getPreferences(MODE_PRIVATE).getString("mods_tree", null)?.let(Uri::parse)
        render()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(24))
            setBackgroundColor(0xFF0D1118.toInt())
        }
        val scroll = ScrollView(this).apply { addView(root) }
        root.addView(ImageView(this).apply {
            setImageResource(R.drawable.aeroblock_wordmark)
            adjustViewBounds = true
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }, LinearLayout.LayoutParams(-1, dp(76)))
        root.addView(TextView(this).apply {
            text = "MOBILE MOD MANAGER"
            textSize = 11f
            letterSpacing = 0.18f
            gravity = Gravity.CENTER
            setTextColor(0xFF24B8F2.toInt())
            setPadding(0, 0, 0, dp(22))
        }, matchWrap())
        status = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFFB7C4D2.toInt())
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setBackgroundColor(0xFF171F2A.toInt())
        }
        root.addView(status, matchWrap())
        root.addView(actionButton("CONNECT GAME MODS FOLDER", 0xFF168CC1.toInt()) {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            startActivityForResult(intent, pickFolder)
        }, buttonParams())
        root.addView(actionButton("IMPORT .JAR MOD", 0xFF26394B.toInt()) {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/java-archive", "application/zip", "application/octet-stream"))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivityForResult(intent, pickMod)
        }, buttonParams())
        root.addView(actionButton("OPEN GAME", 0xFF26394B.toInt()) { openGame() }, buttonParams())
        root.addView(TextView(this).apply {
            text = "IMPORTED MODS"
            textSize = 13f
            setTextColor(0xFF24B8F2.toInt())
            setPadding(0, dp(18), 0, dp(8))
        }, matchWrap())
        modList = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFF4F7FA.toInt())
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setBackgroundColor(0xFF171F2A.toInt())
        }
        root.addView(modList, matchWrap())
        root.addView(TextView(this).apply {
            text = "AeroBlock Mobile manages Java .jar mods for PojavLauncher. Install Fabric or Forge in your game first, then connect that profile's mods folder. The game itself is provided separately."
            textSize = 12f
            setTextColor(0xFF9AA8B8.toInt())
            setPadding(0, dp(18), 0, dp(4))
        }, matchWrap())
        setContentView(scroll)
        refreshStatus()
        refreshMods()
    }

    private fun actionButton(label: String, color: Int, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setTextColor(0xFFFFFFFF.toInt())
        setBackgroundColor(color)
        minHeight = dp(52)
        setOnClickListener { action() }
    }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)
    private fun buttonParams() = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun refreshStatus() {
        status.text = if (modsTree == null) "Game folder: not connected\nConnect the PojavLauncher mods folder before importing."
        else "Game folder: connected\nNew .jar files will be copied into the selected folder."
    }

    private fun refreshMods() {
        val files = File(filesDir, "mods").listFiles()?.filter { it.isFile && it.extension.equals("jar", true) } ?: emptyList()
        modList.text = if (files.isEmpty()) "No imported mods yet." else files.joinToString("\n") { "• " + it.name }
    }

    @Deprecated("Use Activity Result APIs in a future update")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        when (requestCode) {
            pickFolder -> {
                val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                contentResolver.takePersistableUriPermission(uri, flags)
                modsTree = uri
                getPreferences(MODE_PRIVATE).edit().putString("mods_tree", uri.toString()).apply()
                refreshStatus()
                toast("Game mods folder connected")
            }
            pickMod -> importMod(uri)
        }
    }

    private fun importMod(uri: Uri) {
        val name = queryDisplayName(uri) ?: "imported-mod.jar"
        if (!name.endsWith(".jar", true)) { toast("Choose a Java .jar mod file"); return }
        try {
            val localDir = File(filesDir, "mods").apply { mkdirs() }
            val localFile = File(localDir, name)
            contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "Unable to read selected file" }
                FileOutputStream(localFile).use { output -> input.copyTo(output) }
            }
            val target = modsTree
            if (target != null) copyToModsFolder(target, localFile)
            refreshMods()
            toast(if (target == null) "Mod saved. Connect the game's mods folder to install it." else "Mod copied to game folder")
        } catch (error: Exception) {
            toast("Import failed: " + (error.message ?: "storage error"))
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        contentResolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) return cursor.getString(0)
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')
    }

    private fun copyToModsFolder(treeUri: Uri, file: File) {
        val treeId = DocumentsContract.getTreeDocumentId(treeUri)
        val parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeId)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeId)
        contentResolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == file.name) {
                    val old = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(0))
                    DocumentsContract.deleteDocument(contentResolver, old)
                    break
                }
            }
        }
        val destination = DocumentsContract.createDocument(contentResolver, parent, "application/java-archive", file.name)
            ?: error("Selected folder did not accept the mod file")
        contentResolver.openOutputStream(destination, "w").use { output ->
            requireNotNull(output) { "Unable to write to game folder" }
            file.inputStream().use { input -> input.copyTo(output) }
        }
    }

    private fun openGame() {
        val launch = packageManager.getLaunchIntentForPackage(pojavPackage)
        if (launch == null) { toast("PojavLauncher is not installed. Install it, then connect its mods folder."); return }
        try { startActivity(launch) }
        catch (error: Exception) { toast("Could not open PojavLauncher: " + (error.message ?: "launch failed")) }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
