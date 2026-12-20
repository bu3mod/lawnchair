/*
 * Copyright 2026, The Nova-parity fork contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package app.lawnchair.backup

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Process
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import com.android.launcher3.BuildConfig
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.model.DatabaseHelper
import com.android.launcher3.model.ModelDbController
import com.android.launcher3.pm.UserCache
import com.android.launcher3.provider.RestoreDbTask
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Nova-parity (nova-v12): home-screen layout export/import as human-readable
 * JSON. Export reads the favorites table (desktop, dock, folders recursively,
 * widgets by provider) including subgrid half-cell offsets/spans and
 * gridless free-placement normalized positions. Import rebuilds a staged
 * favorites DB and hands it to the same restore path as Nova backup import
 * (restored.db + [RestoreDbTask] + launcher restart), replacing the current
 * layout. Widget appWidgetIds are not portable: widgets are re-created from
 * their provider and may need reconfiguration, exactly like a backup restore
 * on a new device.
 */
object LayoutJson {

    const val SCHEMA = "lawnchair-nova-layout"
    const val SCHEMA_VERSION = 1
    const val MIME_TYPE = "application/json"

    fun generateFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        return "Lawnchair-layout-$stamp.json"
    }

    suspend fun exportTo(context: Context, uri: Uri) = withContext(Dispatchers.IO) {
        val json = buildJson(context)
        context.contentResolver.openOutputStream(uri, "wt")!!.use { out ->
            out.write(json.toString(2).toByteArray(Charsets.UTF_8))
        }
    }

    fun buildJson(context: Context): JSONObject {
        val controller = ModelDbController(context)
        val rows = mutableListOf<JSONObject>()
        controller.query(PROJECTION, null, null, null).use { cursor ->
            while (cursor.moveToNext()) {
                rows.add(rowToJson(cursor))
            }
        }
        val byId = rows.associateBy { it.getLong("id") }
        val folderContents = rows.filter { it.getInt("container") > 0 }
            .groupBy { it.getInt("container").toLong() }

        // Attach folder contents recursively (folders cannot nest in the DB,
        // but stay recursive so the format survives if that ever changes).
        fun attach(item: JSONObject): JSONObject {
            val contents = folderContents[item.getLong("id")].orEmpty()
                .sortedBy { it.optInt("rank") }
            if (contents.isNotEmpty()) {
                item.put("contents", JSONArray(contents.map { attach(it) }))
            }
            return item
        }
        val desktop = rows.filter { it.getInt("container") == Favorites.CONTAINER_DESKTOP }
        val screens = desktop.groupBy { it.getInt("screen") }.toSortedMap().map { (screen, items) ->
            JSONObject()
                .put("screenId", screen)
                .put("items", JSONArray(items.map { attach(it) }))
        }
        val dock = rows.filter { it.getInt("container") == Favorites.CONTAINER_HOTSEAT }
            .sortedBy { it.optInt("rank") }
        val other = rows.filter {
            val container = it.getInt("container")
            container != Favorites.CONTAINER_DESKTOP &&
                container != Favorites.CONTAINER_HOTSEAT && container <= 0
        }
        val idp = LauncherAppState.getIDP(context)
        val prefs2 = PreferenceManager2.getInstance(context)
        return JSONObject()
            .put("schema", SCHEMA)
            .put("schemaVersion", SCHEMA_VERSION)
            .put(
                "exportedAt",
                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(Date()),
            )
            .put(
                "app",
                JSONObject()
                    .put("package", context.packageName)
                    .put("versionName", BuildConfig.VERSION_NAME)
                    .put("versionCode", BuildConfig.VERSION_CODE),
            )
            .put(
                "grid",
                JSONObject()
                    .put("columns", idp.numColumns)
                    .put("rows", idp.numRows)
                    .put("hotseatColumns", idp.numDatabaseHotseatIcons),
            )
            .put(
                "settings",
                JSONObject()
                    .put("freePlacement", prefs2.freePlacement.firstCached())
                    .put("subgridPositioning", prefs2.subgridPositioning.firstCached()),
            )
            .put("screens", JSONArray(screens))
            .put("dock", JSONArray(dock.map { attach(it) }))
            .put("otherItems", JSONArray(other))
            .also { root ->
                // Folder contents were attached above; keep a count for humans.
                root.put("itemCount", rows.size)
                check(byId.size == rows.size) { "duplicate favorite ids" }
            }
    }

    private val PROJECTION = arrayOf(
        Favorites._ID,
        Favorites.TITLE,
        Favorites.INTENT,
        Favorites.CONTAINER,
        Favorites.SCREEN,
        Favorites.CELLX,
        Favorites.CELLY,
        Favorites.SUBCELLX,
        Favorites.SUBCELLY,
        Favorites.FREEX,
        Favorites.FREEY,
        Favorites.NORMX,
        Favorites.NORMY,
        Favorites.SPANX,
        Favorites.SPANY,
        Favorites.SUBSPANX,
        Favorites.SUBSPANY,
        Favorites.ITEM_TYPE,
        Favorites.APPWIDGET_ID,
        Favorites.APPWIDGET_PROVIDER,
        Favorites.APPWIDGET_SOURCE,
        Favorites.RESTORED,
        Favorites.PROFILE_ID,
        Favorites.RANK,
        Favorites.OPTIONS,
    )

    private fun Cursor.stringOrNull(column: String): String? {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) null else getString(index)
    }

    private fun Cursor.intOr(column: String, fallback: Int): Int {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) fallback else getInt(index)
    }

    private fun Cursor.doubleOr(column: String, fallback: Double): Double {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) fallback else getDouble(index)
    }

    private fun rowToJson(cursor: Cursor): JSONObject {
        val itemType = cursor.intOr(Favorites.ITEM_TYPE, -1)
        val intentUri = cursor.stringOrNull(Favorites.INTENT)
        val json = JSONObject()
            .put("id", cursor.getLong(cursor.getColumnIndexOrThrow(Favorites._ID)))
            .put("type", typeName(itemType))
            .put("itemType", itemType)
            .put("title", cursor.stringOrNull(Favorites.TITLE) ?: JSONObject.NULL)
            .put("container", cursor.intOr(Favorites.CONTAINER, Favorites.CONTAINER_UNKNOWN))
            .put("screen", cursor.intOr(Favorites.SCREEN, -1))
            .put("cellX", cursor.intOr(Favorites.CELLX, -1))
            .put("cellY", cursor.intOr(Favorites.CELLY, -1))
            .put("subCellX", cursor.intOr(Favorites.SUBCELLX, 0))
            .put("subCellY", cursor.intOr(Favorites.SUBCELLY, 0))
            .put("spanX", cursor.intOr(Favorites.SPANX, 1))
            .put("spanY", cursor.intOr(Favorites.SPANY, 1))
            .put("subSpanX", cursor.intOr(Favorites.SUBSPANX, 0))
            .put("subSpanY", cursor.intOr(Favorites.SUBSPANY, 0))
            .put("freeX", cursor.doubleOr(Favorites.FREEX, -1.0))
            .put("freeY", cursor.doubleOr(Favorites.FREEY, -1.0))
            .put("normX", cursor.doubleOr(Favorites.NORMX, -1.0))
            .put("normY", cursor.doubleOr(Favorites.NORMY, -1.0))
            .put("rank", cursor.intOr(Favorites.RANK, 0))
            .put("profileId", cursor.intOr(Favorites.PROFILE_ID, 0))
            .put("options", cursor.intOr(Favorites.OPTIONS, 0))
        if (intentUri != null) {
            json.put("intent", intentUri)
            runCatching { Intent.parseUri(intentUri, 0) }.getOrNull()?.let { intent ->
                intent.component?.let { component ->
                    json.put("component", component.flattenToString())
                    json.put("package", component.packageName)
                }
                intent.`package`?.let { json.put("package", it) }
            }
        }
        if (itemType == Favorites.ITEM_TYPE_APPWIDGET ||
            itemType == Favorites.ITEM_TYPE_CUSTOM_APPWIDGET
        ) {
            json.put(
                "widgetProvider",
                cursor.stringOrNull(Favorites.APPWIDGET_PROVIDER) ?: JSONObject.NULL,
            )
            json.put("appWidgetId", cursor.intOr(Favorites.APPWIDGET_ID, -1))
            json.put("appWidgetSource", cursor.intOr(Favorites.APPWIDGET_SOURCE, -1))
            json.put(
                "widgetNote",
                "appWidgetId is device-local; import re-creates the widget " +
                    "from widgetProvider and it may need reconfiguration.",
            )
        }
        return json
    }

    private fun typeName(itemType: Int): String = when (itemType) {
        Favorites.ITEM_TYPE_APPLICATION -> "app"
        Favorites.ITEM_TYPE_SHORTCUT -> "shortcut"
        Favorites.ITEM_TYPE_FOLDER -> "folder"
        Favorites.ITEM_TYPE_APPWIDGET -> "widget"
        Favorites.ITEM_TYPE_CUSTOM_APPWIDGET -> "customWidget"
        Favorites.ITEM_TYPE_DEEP_SHORTCUT -> "deepShortcut"
        Favorites.ITEM_TYPE_APP_PAIR -> "appPair"
        else -> "unknown"
    }

    /**
     * Replaces the current layout with the JSON at [uri]. Caller must restart
     * the launcher afterwards (same as backup restore) so the staged DB is
     * swapped in and widgets are rebound by the restore task.
     *
     * @return number of imported items
     */
    suspend fun importFrom(context: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)!!.use {
            it.readBytes().toString(Charsets.UTF_8)
        }
        val root = JSONObject(text)
        require(root.optString("schema") == SCHEMA) { "not a $SCHEMA file" }
        require(root.optInt("schemaVersion", -1) == SCHEMA_VERSION) {
            "unsupported schemaVersion ${root.optInt("schemaVersion", -1)}"
        }
        val items = mutableListOf<JSONObject>()
        fun collect(array: JSONArray?) {
            if (array == null) return
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                items.add(item)
                collect(item.optJSONArray("contents"))
            }
        }
        root.optJSONArray("screens")?.let { screens ->
            for (i in 0 until screens.length()) {
                collect(screens.getJSONObject(i).optJSONArray("items"))
            }
        }
        collect(root.optJSONArray("dock"))
        collect(root.optJSONArray("otherItems"))
        require(items.isNotEmpty()) { "no items in layout JSON" }

        val profileId = UserCache.INSTANCE.get(context)
            .getSerialNumberForUser(Process.myUserHandle())
        val stagedFile = File(context.cacheDir, "layout-json-restored.db")
        stagedFile.delete()
        val db = SQLiteDatabase.openOrCreateDatabase(stagedFile, null)
        db.use {
            it.version = DatabaseHelper.SCHEMA_VERSION
            Favorites.addTableToDb(it, profileId, false)
            it.beginTransaction()
            try {
                for (item in items) {
                    it.insertOrThrow(Favorites.TABLE_NAME, null, itemToValues(item, profileId))
                }
                it.setTransactionSuccessful()
            } finally {
                it.endTransaction()
            }
        }
        val restoredFile = context.getDatabasePath(LawnchairBackup.RESTORED_DB_FILE_NAME)
        restoredFile.parentFile?.mkdirs()
        stagedFile.copyTo(restoredFile, overwrite = true)
        stagedFile.delete()

        applyGridAndSettings(context, root)
        RestoreDbTask.performRestore(context, ModelDbController(context))
        items.size
    }

    private fun itemToValues(item: JSONObject, profileId: Long): ContentValues {
        val itemType = item.optInt("itemType", Favorites.ITEM_TYPE_APPLICATION)
        val isWidget = itemType == Favorites.ITEM_TYPE_APPWIDGET ||
            itemType == Favorites.ITEM_TYPE_CUSTOM_APPWIDGET
        return ContentValues().apply {
            put(Favorites._ID, item.getLong("id"))
            if (!item.isNull("title")) put(Favorites.TITLE, item.optString("title"))
            if (!item.isNull("intent")) put(Favorites.INTENT, item.optString("intent"))
            put(Favorites.CONTAINER, item.optInt("container", Favorites.CONTAINER_DESKTOP))
            put(Favorites.SCREEN, item.optInt("screen", -1))
            put(Favorites.CELLX, item.optInt("cellX", -1))
            put(Favorites.CELLY, item.optInt("cellY", -1))
            put(Favorites.SUBCELLX, item.optInt("subCellX", 0))
            put(Favorites.SUBCELLY, item.optInt("subCellY", 0))
            put(Favorites.FREEX, item.optDouble("freeX", -1.0))
            put(Favorites.FREEY, item.optDouble("freeY", -1.0))
            put(Favorites.NORMX, item.optDouble("normX", -1.0))
            put(Favorites.NORMY, item.optDouble("normY", -1.0))
            put(Favorites.SPANX, item.optInt("spanX", 1))
            put(Favorites.SPANY, item.optInt("spanY", 1))
            put(Favorites.SUBSPANX, item.optInt("subSpanX", 0))
            put(Favorites.SUBSPANY, item.optInt("subSpanY", 0))
            put(Favorites.ITEM_TYPE, itemType)
            // Widget ids are device-local; -1 + restored flags make the loader
            // rebind from the provider (may need user reconfiguration).
            put(Favorites.APPWIDGET_ID, if (isWidget) -1 else item.optInt("appWidgetId", -1))
            if (!item.isNull("widgetProvider")) {
                put(Favorites.APPWIDGET_PROVIDER, item.optString("widgetProvider"))
            }
            put(Favorites.APPWIDGET_SOURCE, item.optInt("appWidgetSource", -1))
            put(Favorites.RESTORED, if (isWidget) 1 else 0)
            put(Favorites.PROFILE_ID, profileId)
            put(Favorites.RANK, item.optInt("rank", 0))
            put(Favorites.OPTIONS, item.optInt("options", 0))
        }
    }

    private suspend fun applyGridAndSettings(context: Context, root: JSONObject) {
        root.optJSONObject("grid")?.let { grid ->
            val prefs = PreferenceManager.getInstance(context)
            prefs.sp.edit().apply {
                if (grid.has("columns")) putInt(prefs.workspaceColumns.key, grid.getInt("columns"))
                if (grid.has("rows")) putInt(prefs.workspaceRows.key, grid.getInt("rows"))
                if (grid.has("hotseatColumns")) {
                    putInt(prefs.hotseatColumns.key, grid.getInt("hotseatColumns"))
                }
            }.commit()
        }
        root.optJSONObject("settings")?.let { settings ->
            PreferenceManager2.getInstance(context).preferencesDataStore.edit { prefs ->
                if (settings.has("freePlacement")) {
                    prefs[booleanPreferencesKey("free_placement")] =
                        settings.getBoolean("freePlacement")
                }
                if (settings.has("subgridPositioning")) {
                    prefs[booleanPreferencesKey("subgrid_positioning")] =
                        settings.getBoolean("subgridPositioning")
                }
            }
        }
    }

    /** Component flattening helper kept for schema documentation/tests. */
    fun flatten(component: ComponentName): String = component.flattenToString()
}
