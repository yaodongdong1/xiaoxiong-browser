package com.xiaoxiong.browser.storage;

import androidx.annotation.NonNull;
import androidx.room.DatabaseConfiguration;
import androidx.room.InvalidationTracker;
import androidx.room.RoomDatabase;
import androidx.room.RoomOpenHelper;
import androidx.room.migration.AutoMigrationSpec;
import androidx.room.migration.Migration;
import androidx.room.util.DBUtil;
import androidx.room.util.TableInfo;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import java.lang.Class;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.Generated;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class AppDatabase_Impl extends AppDatabase {
  private volatile ScriptDao _scriptDao;

  private volatile WindowDao _windowDao;

  private volatile ScheduledTaskDao _scheduledTaskDao;

  @Override
  @NonNull
  protected SupportSQLiteOpenHelper createOpenHelper(@NonNull final DatabaseConfiguration config) {
    final SupportSQLiteOpenHelper.Callback _openCallback = new RoomOpenHelper(config, new RoomOpenHelper.Delegate(1) {
      @Override
      public void createAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `scripts` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `astJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `script_versions` (`pid` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `scriptId` TEXT NOT NULL, `version` INTEGER NOT NULL, `astJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `windows` (`id` TEXT NOT NULL, `label` TEXT NOT NULL, `currentUrl` TEXT NOT NULL, `currentHtml` TEXT NOT NULL, `status` TEXT NOT NULL, `scriptId` TEXT, `lastRunAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `scheduled_tasks` (`id` TEXT NOT NULL, `scriptId` TEXT NOT NULL, `windowId` TEXT, `intervalMs` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, `nextRunAt` INTEGER NOT NULL, `lastRunAt` INTEGER, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)");
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'd287b43d235ca6f197aca4438dd15ea0')");
      }

      @Override
      public void dropAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS `scripts`");
        db.execSQL("DROP TABLE IF EXISTS `script_versions`");
        db.execSQL("DROP TABLE IF EXISTS `windows`");
        db.execSQL("DROP TABLE IF EXISTS `scheduled_tasks`");
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onDestructiveMigration(db);
          }
        }
      }

      @Override
      public void onCreate(@NonNull final SupportSQLiteDatabase db) {
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onCreate(db);
          }
        }
      }

      @Override
      public void onOpen(@NonNull final SupportSQLiteDatabase db) {
        mDatabase = db;
        internalInitInvalidationTracker(db);
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onOpen(db);
          }
        }
      }

      @Override
      public void onPreMigrate(@NonNull final SupportSQLiteDatabase db) {
        DBUtil.dropFtsSyncTriggers(db);
      }

      @Override
      public void onPostMigrate(@NonNull final SupportSQLiteDatabase db) {
      }

      @Override
      @NonNull
      public RoomOpenHelper.ValidationResult onValidateSchema(
          @NonNull final SupportSQLiteDatabase db) {
        final HashMap<String, TableInfo.Column> _columnsScripts = new HashMap<String, TableInfo.Column>(7);
        _columnsScripts.put("id", new TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScripts.put("name", new TableInfo.Column("name", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScripts.put("description", new TableInfo.Column("description", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScripts.put("astJson", new TableInfo.Column("astJson", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScripts.put("createdAt", new TableInfo.Column("createdAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScripts.put("updatedAt", new TableInfo.Column("updatedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScripts.put("deletedAt", new TableInfo.Column("deletedAt", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysScripts = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesScripts = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoScripts = new TableInfo("scripts", _columnsScripts, _foreignKeysScripts, _indicesScripts);
        final TableInfo _existingScripts = TableInfo.read(db, "scripts");
        if (!_infoScripts.equals(_existingScripts)) {
          return new RoomOpenHelper.ValidationResult(false, "scripts(com.xiaoxiong.browser.storage.ScriptEntity).\n"
                  + " Expected:\n" + _infoScripts + "\n"
                  + " Found:\n" + _existingScripts);
        }
        final HashMap<String, TableInfo.Column> _columnsScriptVersions = new HashMap<String, TableInfo.Column>(5);
        _columnsScriptVersions.put("pid", new TableInfo.Column("pid", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScriptVersions.put("scriptId", new TableInfo.Column("scriptId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScriptVersions.put("version", new TableInfo.Column("version", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScriptVersions.put("astJson", new TableInfo.Column("astJson", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScriptVersions.put("createdAt", new TableInfo.Column("createdAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysScriptVersions = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesScriptVersions = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoScriptVersions = new TableInfo("script_versions", _columnsScriptVersions, _foreignKeysScriptVersions, _indicesScriptVersions);
        final TableInfo _existingScriptVersions = TableInfo.read(db, "script_versions");
        if (!_infoScriptVersions.equals(_existingScriptVersions)) {
          return new RoomOpenHelper.ValidationResult(false, "script_versions(com.xiaoxiong.browser.storage.ScriptVersionEntity).\n"
                  + " Expected:\n" + _infoScriptVersions + "\n"
                  + " Found:\n" + _existingScriptVersions);
        }
        final HashMap<String, TableInfo.Column> _columnsWindows = new HashMap<String, TableInfo.Column>(8);
        _columnsWindows.put("id", new TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsWindows.put("label", new TableInfo.Column("label", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsWindows.put("currentUrl", new TableInfo.Column("currentUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsWindows.put("currentHtml", new TableInfo.Column("currentHtml", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsWindows.put("status", new TableInfo.Column("status", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsWindows.put("scriptId", new TableInfo.Column("scriptId", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsWindows.put("lastRunAt", new TableInfo.Column("lastRunAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsWindows.put("updatedAt", new TableInfo.Column("updatedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysWindows = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesWindows = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoWindows = new TableInfo("windows", _columnsWindows, _foreignKeysWindows, _indicesWindows);
        final TableInfo _existingWindows = TableInfo.read(db, "windows");
        if (!_infoWindows.equals(_existingWindows)) {
          return new RoomOpenHelper.ValidationResult(false, "windows(com.xiaoxiong.browser.storage.WindowEntity).\n"
                  + " Expected:\n" + _infoWindows + "\n"
                  + " Found:\n" + _existingWindows);
        }
        final HashMap<String, TableInfo.Column> _columnsScheduledTasks = new HashMap<String, TableInfo.Column>(8);
        _columnsScheduledTasks.put("id", new TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScheduledTasks.put("scriptId", new TableInfo.Column("scriptId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScheduledTasks.put("windowId", new TableInfo.Column("windowId", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScheduledTasks.put("intervalMs", new TableInfo.Column("intervalMs", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScheduledTasks.put("enabled", new TableInfo.Column("enabled", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScheduledTasks.put("nextRunAt", new TableInfo.Column("nextRunAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScheduledTasks.put("lastRunAt", new TableInfo.Column("lastRunAt", "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsScheduledTasks.put("createdAt", new TableInfo.Column("createdAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysScheduledTasks = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesScheduledTasks = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoScheduledTasks = new TableInfo("scheduled_tasks", _columnsScheduledTasks, _foreignKeysScheduledTasks, _indicesScheduledTasks);
        final TableInfo _existingScheduledTasks = TableInfo.read(db, "scheduled_tasks");
        if (!_infoScheduledTasks.equals(_existingScheduledTasks)) {
          return new RoomOpenHelper.ValidationResult(false, "scheduled_tasks(com.xiaoxiong.browser.storage.ScheduledTaskEntity).\n"
                  + " Expected:\n" + _infoScheduledTasks + "\n"
                  + " Found:\n" + _existingScheduledTasks);
        }
        return new RoomOpenHelper.ValidationResult(true, null);
      }
    }, "d287b43d235ca6f197aca4438dd15ea0", "12d6a8cfbfd4acc65c569f861eaa81cb");
    final SupportSQLiteOpenHelper.Configuration _sqliteConfig = SupportSQLiteOpenHelper.Configuration.builder(config.context).name(config.name).callback(_openCallback).build();
    final SupportSQLiteOpenHelper _helper = config.sqliteOpenHelperFactory.create(_sqliteConfig);
    return _helper;
  }

  @Override
  @NonNull
  protected InvalidationTracker createInvalidationTracker() {
    final HashMap<String, String> _shadowTablesMap = new HashMap<String, String>(0);
    final HashMap<String, Set<String>> _viewTables = new HashMap<String, Set<String>>(0);
    return new InvalidationTracker(this, _shadowTablesMap, _viewTables, "scripts","script_versions","windows","scheduled_tasks");
  }

  @Override
  public void clearAllTables() {
    super.assertNotMainThread();
    final SupportSQLiteDatabase _db = super.getOpenHelper().getWritableDatabase();
    try {
      super.beginTransaction();
      _db.execSQL("DELETE FROM `scripts`");
      _db.execSQL("DELETE FROM `script_versions`");
      _db.execSQL("DELETE FROM `windows`");
      _db.execSQL("DELETE FROM `scheduled_tasks`");
      super.setTransactionSuccessful();
    } finally {
      super.endTransaction();
      _db.query("PRAGMA wal_checkpoint(FULL)").close();
      if (!_db.inTransaction()) {
        _db.execSQL("VACUUM");
      }
    }
  }

  @Override
  @NonNull
  protected Map<Class<?>, List<Class<?>>> getRequiredTypeConverters() {
    final HashMap<Class<?>, List<Class<?>>> _typeConvertersMap = new HashMap<Class<?>, List<Class<?>>>();
    _typeConvertersMap.put(ScriptDao.class, ScriptDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(WindowDao.class, WindowDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(ScheduledTaskDao.class, ScheduledTaskDao_Impl.getRequiredConverters());
    return _typeConvertersMap;
  }

  @Override
  @NonNull
  public Set<Class<? extends AutoMigrationSpec>> getRequiredAutoMigrationSpecs() {
    final HashSet<Class<? extends AutoMigrationSpec>> _autoMigrationSpecsSet = new HashSet<Class<? extends AutoMigrationSpec>>();
    return _autoMigrationSpecsSet;
  }

  @Override
  @NonNull
  public List<Migration> getAutoMigrations(
      @NonNull final Map<Class<? extends AutoMigrationSpec>, AutoMigrationSpec> autoMigrationSpecs) {
    final List<Migration> _autoMigrations = new ArrayList<Migration>();
    return _autoMigrations;
  }

  @Override
  public ScriptDao scriptDao() {
    if (_scriptDao != null) {
      return _scriptDao;
    } else {
      synchronized(this) {
        if(_scriptDao == null) {
          _scriptDao = new ScriptDao_Impl(this);
        }
        return _scriptDao;
      }
    }
  }

  @Override
  public WindowDao windowDao() {
    if (_windowDao != null) {
      return _windowDao;
    } else {
      synchronized(this) {
        if(_windowDao == null) {
          _windowDao = new WindowDao_Impl(this);
        }
        return _windowDao;
      }
    }
  }

  @Override
  public ScheduledTaskDao scheduledTaskDao() {
    if (_scheduledTaskDao != null) {
      return _scheduledTaskDao;
    } else {
      synchronized(this) {
        if(_scheduledTaskDao == null) {
          _scheduledTaskDao = new ScheduledTaskDao_Impl(this);
        }
        return _scheduledTaskDao;
      }
    }
  }
}
