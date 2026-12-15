package io.github.official_knightly.aeroblock.mobile

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()
    private val pickFolder = 4102
    private var modsTree: Uri? = null
    private lateinit var source: Spinner
    private lateinit var search: EditText
    private lateinit var key: EditText
    private lateinit var status: TextView
    private lateinit var results: LinearLayout
    private val prefs by lazy { getSharedPreferences("aeroblock_mobile", MODE_PRIVATE) }
    data class Mod(val id: String, val name: String, val description: String)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        modsTree = prefs.getString("mods_tree", null)?.let(Uri::parse)
        val root = LinearLayout(this).apply { orientation = 1; setPadding(dp(18), dp(18), dp(18), dp(18)); setBackgroundColor(0xFF0D1118.toInt()) }
        val scroll = ScrollView(this).apply { addView(root) }
        root.addView(ImageView(this).apply { setImageResource(R.drawable.aeroblock_wordmark); adjustViewBounds = true }, LinearLayout.LayoutParams(-1, dp(72)))
        root.addView(label("MODRINTH + CURSEFORGE", 0xFF24B8F2.toInt(), 12f).apply { gravity = android.view.Gravity.CENTER })
        source = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Modrinth", "CurseForge")) }
        root.addView(source, params())
        search = EditText(this).apply { hint = "Search Minecraft mods"; setTextColor(-1); setSingleLine() }
        root.addView(search, params())
        key = EditText(this).apply { hint = "CurseForge API key"; setTextColor(-1); setSingleLine(); inputType = 129; visibility = View.GONE }
        root.addView(key, params())
        source.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) {}
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { key.visibility = if (position == 1) View.VISIBLE else View.GONE }
        }
        root.addView(button("SEARCH MODS") { searchMods() }, params())
        root.addView(button("CONNECT JAVA PROFILE MODS FOLDER") { chooseFolder() }, params())
        status = label("Ready. Search Modrinth or CurseForge.", 0xFFB7C4D2.toInt(), 13f)
        root.addView(status, params())
        results = LinearLayout(this).apply { orientation = 1 }
        root.addView(results, params())
        root.addView(label("This mobile build searches mod catalogs and installs Java mod JARs into a folder you select. It does not yet contain a Minecraft game runtime or launch Java Edition. Bedrock/Pocket runtime support is not implemented. No external launcher is used.", 0xFF9AA8B8.toInt(), 12f))
        setContentView(scroll)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun params() = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) }
    private fun label(s: String, color: Int, size: Float) = TextView(this).apply { text = s; setTextColor(color); textSize = size }
    private fun button(s: String, action: () -> Unit) = Button(this).apply { text = s; isAllCaps = false; setTextColor(-1); setBackgroundColor(0xFF176F9C.toInt()); setOnClickListener { action() } }

    private fun chooseFolder() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply { addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) }, pickFolder)
    }

    private fun http(url: String, headers: Map<String, String> = emptyMap()): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 20000
        c.setRequestProperty("User-Agent", "AeroBlock/1.0 (Android)")
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        try {
            val body = (if (c.responseCode in 200..299) c.inputStream else c.errorStream).bufferedReader().use { it.readText() }
            if (c.responseCode !in 200..299) error("HTTP " + c.responseCode + ": " + body.take(160))
            return body
        } finally { c.disconnect() }
    }

    private fun searchMods() {
        val term = search.text.toString().trim()
        if (term.isEmpty()) { toast("Enter a search term"); return }
        val cfKey = key.text.toString().trim()
        val cf = source.selectedItemPosition == 1
        if (cf && cfKey.isEmpty()) { toast("CurseForge requires an API key"); return }
        status.text = "Searching…"; results.removeAllViews()
        io.execute {
            try {
                val q = URLEncoder.encode(term, "UTF-8")
                val items = if (!cf) {
                    val arr = JSONObject(http("https://api.modrinth.com/v2/search?query=" + q + "&limit=25&facets=%5B%5B%22project_type%3Amod%22%5D%5D")).getJSONArray("hits")
                    (0 until arr.length()).map { i -> arr.getJSONObject(i).let { Mod(it.getString("project_id"), it.optString("title"), it.optString("description")) } }
                } else {
                    val arr = JSONObject(http("https://api.curseforge.com/v1/mods/search?gameId=432&classId=6&pageSize=25&searchFilter=" + q, mapOf("x-api-key" to cfKey))).getJSONArray("data")
                    (0 until arr.length()).map { i -> arr.getJSONObject(i).let { Mod(it.getInt("id").toString(), it.optString("name"), it.optString("summary")) } }
                }
                runOnUiThread {
                    status.text = "Found " + items.size + " mods"
                    items.forEach { mod ->
                        val card = LinearLayout(this).apply { orientation = 1; setPadding(dp(12), dp(10), dp(12), dp(10)); setBackgroundColor(0xFF171F2A.toInt()) }
                        card.addView(label(mod.name, -1, 15f))
                        card.addView(label(mod.description, 0xFF9AA8B8.toInt(), 12f))
                        card.addView(button("DOWNLOAD / INSTALL") { install(mod, cf, cfKey) })
                        results.addView(card, params())
                    }
                }
            } catch (e: Exception) { runOnUiThread { status.text = "Search failed: " + e.message } }
        }
    }

    private fun install(mod: Mod, cf: Boolean, cfKey: String) {
        status.text = "Downloading " + mod.name + "…"
        io.execute {
            try {
                val fileUrl: String
                val fileName: String
                if (!cf) {
                    val arr = org.json.JSONArray(http("https://api.modrinth.com/v2/project/" + mod.id + "/version?loaders=%5B%22fabric%22%2C%22forge%22%2C%22neoforge%22%5D"))
                    if (arr.length() == 0) error("No compatible releases found")
                    val files = arr.getJSONObject(0).getJSONArray("files")
                    val file = (0 until files.length()).map { files.getJSONObject(it) }.firstOrNull { it.optBoolean("primary") } ?: files.getJSONObject(0)
                    fileUrl = file.getString("url"); fileName = file.getString("filename")
                } else {
                    val arr = JSONObject(http("https://api.curseforge.com/v1/mods/" + mod.id + "/files?pageSize=1", mapOf("x-api-key" to cfKey))).getJSONArray("data")
                    if (arr.length() == 0) error("No release files found")
                    val file = arr.getJSONObject(0)
                    fileUrl = file.optString("downloadUrl")
                    if (!fileUrl.startsWith("https://")) error("CurseForge did not provide a direct download URL")
                    fileName = file.getString("fileName")
                }
                if (!fileName.endsWith(".jar", true)) error("Selected file is not a Java mod JAR")
                val bytes = URL(fileUrl).openStream().use { it.readBytes() }
                if (bytes.isEmpty() || bytes.size > 300 * 1024 * 1024) error("Invalid or oversized file")
                val local = File(cacheDir, fileName.replace(Regex("[^A-Za-z0-9._-]"), "_"))
                FileOutputStream(local).use { it.write(bytes) }
                modsTree?.let { copyToFolder(it, local) }
                runOnUiThread { status.text = if (modsTree == null) "Downloaded " + local.name + ". Connect a profile mods folder to install." else "Installed " + local.name + " into selected folder." }
            } catch (e: Exception) { runOnUiThread { status.text = "Install failed: " + e.message } }
        }
    }

    private fun copyToFolder(tree: Uri, file: File) {
        val id = android.provider.DocumentsContract.getTreeDocumentId(tree)
        val parent = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, id)
        val children = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
        contentResolver.query(children, arrayOf(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID, android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
            while (c.moveToNext()) if (c.getString(1) == file.name) {
                android.provider.DocumentsContract.deleteDocument(contentResolver, android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0))); break
            }
        }
        val dest = android.provider.DocumentsContract.createDocument(contentResolver, parent, "application/java-archive", file.name) ?: error("Cannot write to selected folder")
        contentResolver.openOutputStream(dest, "w").use { out -> requireNotNull(out); file.inputStream().use { it.copyTo(out) } }
    }

    @Deprecated("Use Activity Result APIs in a future update")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickFolder && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            contentResolver.takePersistableUriPermission(uri, flags)
            modsTree = uri; prefs.edit().putString("mods_tree", uri.toString()).apply()
            status.text = "Profile mods folder connected."
        }
    }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}