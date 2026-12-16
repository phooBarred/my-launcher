package com.mylauncher

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.os.Process
import android.util.Xml
import com.android.launcher3.model.DeviceGridState
import com.android.launcher3.util.ComponentKey
import com.mylauncher.LawnchairProto
import com.mylauncher.backup.LawnchairBackup
import java.io.File
import org.xmlpull.v1.XmlPullParser

/** Only ever operate on the private staging copy. The original document remains read-only. */
object ImportLayout {
    private const val oldPackage = "heartguard.heartguard.main.mw"
    private const val currentPackage = "app.quietupdates"

    fun validate(context: Context, stage: File) {
        val apps = requireNotNull(context.getSystemService(android.content.pm.LauncherApps::class.java))
        val installed = apps.profiles.flatMap { profile ->
            runCatching { apps.getActivityList(null, profile) }.getOrDefault(emptyList())
        }.associateBy { ComponentKey(it.componentName, it.user).toString() }
        val current = context.packageManager.getLaunchIntentForPackage(currentPackage)?.component
        val missing = sortedSetOf<String>()
        fun database(name: String, inspect: (SQLiteDatabase) -> Unit) {
            val file = File(stage, name)
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                require(db.isDatabaseIntegrityOk)
                db.rawQuery("PRAGMA foreign_key_check", null).use { require(!it.moveToFirst()) }
                db.rawQuery("SELECT 1 FROM sqlite_master WHERE type = 'trigger'", null).use { require(!it.moveToFirst()) }
                inspect(db)
                db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
            }
        }
        database("preferences") { db ->
            require(db.version == 3)
            val updates = mutableListOf<Pair<Int, String>>()
            db.rawQuery("SELECT id, item_info FROM FolderItems ORDER BY folderId, rank", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val original = cursor.getString(1) ?: continue
                    val parsed = requireNotNull(ComponentKey.fromString(original))
                    val key = if (parsed.componentName.packageName == oldPackage && original.endsWith("#0") && current != null) {
                        ComponentKey(current, Process.myUserHandle()).toString()
                    } else original
                    if (key != original) updates.add(cursor.getInt(0) to key)
                    if (key !in installed) missing.add(if (parsed.componentName.packageName == oldPackage) currentPackage else parsed.componentName.packageName)
                }
            }
            updates.forEach { (id, key) ->
                db.execSQL("UPDATE FolderItems SET item_info=? WHERE id=?", arrayOf<Any>(key, id))
            }
        }
        database("launcher.db") { db ->
            require(db.version == com.android.launcher3.model.DatabaseHelper.SCHEMA_VERSION)
            val updates = mutableListOf<Pair<Int, String>>()
            db.rawQuery("SELECT _id, intent FROM favorites WHERE itemType=0 AND intent IS NOT NULL", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val intent = Intent.parseUri(cursor.getString(1), 0)
                    val component = intent.component ?: continue
                    if (component.packageName == oldPackage && current != null) {
                        intent.component = current
                        if (intent.getPackage() == oldPackage) intent.setPackage(currentPackage)
                        updates.add(cursor.getInt(0) to intent.toUri(0))
                    }
                    val active = requireNotNull(intent.component)
                    if (installed.values.none { it.componentName == active }) missing.add(active.packageName)
                }
            }
            updates.forEach { (id, value) ->
                db.execSQL("UPDATE favorites SET intent=? WHERE _id=?", arrayOf<Any>(value, id))
            }
        }
        File(stage, "com.android.launcher3.prefs.xml").inputStream().use { stream ->
            val parser = Xml.newPullParser()
            parser.setInput(stream, "UTF-8")
            require(parser.nextTag() == XmlPullParser.START_TAG && parser.name == "map")
            while (parser.next() != XmlPullParser.END_DOCUMENT) { /* verify complete XML */ }
        }
        File(stage, "missing").writeText(missing.joinToString("\n"))
    }

    // Apply before any provider, DataStore or Room instance opens these files.
    fun applyPending(context: Context) {
        val stage = File(context.noBackupFilesDir, "incoming")
        val ready = File(stage, "ready")
        if (!ready.exists()) return
        val previous = File(context.noBackupFilesDir, "before-import")
        val files = LawnchairBackup.getFiles(context, true)
        val targets = files.values.flatMap { file ->
            listOf(file, File(file.path + "-wal"), File(file.path + "-shm"), File(file.path + "-journal"), File(file.path + ".bak"))
        }
        try {
            if (!File(stage, "saved").exists()) {
                previous.deleteRecursively()
                check(previous.mkdirs())
                val homeFiles = context.databaseList().filter {
                    it.startsWith("launcher") && it.contains(".db")
                }.map { context.getDatabasePath(it) }
                (targets + homeFiles).distinct().filter { it.isFile }.forEach { it.copyTo(File(previous, it.name)) }
                check(File(stage, "saved").createNewFile())
            }
            files.forEach { (name, target) ->
                target.parentFile?.mkdirs()
                File(stage, name).copyTo(target, overwrite = true)
            }
            targets.filterNot { it in files.values }.forEach { it.delete() }
            val grid = LawnchairProto.GridState.parseFrom(File(stage, "grid").readBytes())
            // During attachBaseContext the application context is not registered yet.
            val prefs = context.getSharedPreferences(
                com.android.launcher3.LauncherFiles.SHARED_PREFERENCES_KEY, Context.MODE_PRIVATE,
            )
            check(prefs.edit()
                .putString(DeviceGridState.KEY_WORKSPACE_SIZE, grid.gridSize)
                .putInt(DeviceGridState.KEY_HOTSEAT_COUNT, grid.hotseatCount)
                .putInt(DeviceGridState.KEY_DEVICE_TYPE, grid.deviceType)
                .commit())
            File(stage, "missing").copyTo(File(context.noBackupFilesDir, "import-result"), overwrite = true)
        } catch (e: Exception) {
            android.util.Log.e("ImportLayout", "Restore failed during restart", e)
            if (File(stage, "saved").exists()) {
                targets.forEach { target ->
                    val old = File(previous, target.name)
                    if (old.exists()) old.copyTo(target, overwrite = true) else target.delete()
                }
            }
            File(context.noBackupFilesDir, "import-result").writeText("!")
        } finally {
            stage.deleteRecursively()
        }
    }

    fun report(activity: Activity) {
        val result = File(activity.noBackupFilesDir, "import-result")
        if (!result.exists()) return
        val missing = result.readText()
        val message = when (missing) {
            "!" -> "Could not import the backup. The previous settings were retained."
            "" -> "All listed apps are available."
            else -> "These apps are unavailable on this device. Their drawer entries have been kept.\n\n" + missing
        }
        activity.window.decorView.post {
            if (!activity.isFinishing && !activity.isDestroyed) {
                AlertDialog.Builder(activity)
                    .setTitle(if (missing == "!") "Restore failed" else "Restore complete")
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok) { _, _ -> result.delete() }
                    .show()
            }
        }
    }
}
