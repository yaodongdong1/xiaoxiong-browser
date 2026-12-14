package com.xiaoxiong.browser.storage;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityDeletionOrUpdateAdapter;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Long;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class ScheduledTaskDao_Impl implements ScheduledTaskDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<ScheduledTaskEntity> __insertionAdapterOfScheduledTaskEntity;

  private final EntityDeletionOrUpdateAdapter<ScheduledTaskEntity> __updateAdapterOfScheduledTaskEntity;

  public ScheduledTaskDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfScheduledTaskEntity = new EntityInsertionAdapter<ScheduledTaskEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `scheduled_tasks` (`id`,`scriptId`,`windowId`,`intervalMs`,`enabled`,`nextRunAt`,`lastRunAt`,`createdAt`) VALUES (?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ScheduledTaskEntity entity) {
        statement.bindString(1, entity.getId());
        statement.bindString(2, entity.getScriptId());
        if (entity.getWindowId() == null) {
          statement.bindNull(3);
        } else {
          statement.bindString(3, entity.getWindowId());
        }
        statement.bindLong(4, entity.getIntervalMs());
        final int _tmp = entity.getEnabled() ? 1 : 0;
        statement.bindLong(5, _tmp);
        statement.bindLong(6, entity.getNextRunAt());
        if (entity.getLastRunAt() == null) {
          statement.bindNull(7);
        } else {
          statement.bindLong(7, entity.getLastRunAt());
        }
        statement.bindLong(8, entity.getCreatedAt());
      }
    };
    this.__updateAdapterOfScheduledTaskEntity = new EntityDeletionOrUpdateAdapter<ScheduledTaskEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE OR ABORT `scheduled_tasks` SET `id` = ?,`scriptId` = ?,`windowId` = ?,`intervalMs` = ?,`enabled` = ?,`nextRunAt` = ?,`lastRunAt` = ?,`createdAt` = ? WHERE `id` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ScheduledTaskEntity entity) {
        statement.bindString(1, entity.getId());
        statement.bindString(2, entity.getScriptId());
        if (entity.getWindowId() == null) {
          statement.bindNull(3);
        } else {
          statement.bindString(3, entity.getWindowId());
        }
        statement.bindLong(4, entity.getIntervalMs());
        final int _tmp = entity.getEnabled() ? 1 : 0;
        statement.bindLong(5, _tmp);
        statement.bindLong(6, entity.getNextRunAt());
        if (entity.getLastRunAt() == null) {
          statement.bindNull(7);
        } else {
          statement.bindLong(7, entity.getLastRunAt());
        }
        statement.bindLong(8, entity.getCreatedAt());
        statement.bindString(9, entity.getId());
      }
    };
  }

  @Override
  public Object upsert(final ScheduledTaskEntity t, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfScheduledTaskEntity.insert(t);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object update(final ScheduledTaskEntity t, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __updateAdapterOfScheduledTaskEntity.handle(t);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object listDue(final long now,
      final Continuation<? super List<ScheduledTaskEntity>> $completion) {
    final String _sql = "SELECT * FROM scheduled_tasks WHERE enabled = 1 AND nextRunAt <= ? ORDER BY nextRunAt ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, now);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<ScheduledTaskEntity>>() {
      @Override
      @NonNull
      public List<ScheduledTaskEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfScriptId = CursorUtil.getColumnIndexOrThrow(_cursor, "scriptId");
          final int _cursorIndexOfWindowId = CursorUtil.getColumnIndexOrThrow(_cursor, "windowId");
          final int _cursorIndexOfIntervalMs = CursorUtil.getColumnIndexOrThrow(_cursor, "intervalMs");
          final int _cursorIndexOfEnabled = CursorUtil.getColumnIndexOrThrow(_cursor, "enabled");
          final int _cursorIndexOfNextRunAt = CursorUtil.getColumnIndexOrThrow(_cursor, "nextRunAt");
          final int _cursorIndexOfLastRunAt = CursorUtil.getColumnIndexOrThrow(_cursor, "lastRunAt");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final List<ScheduledTaskEntity> _result = new ArrayList<ScheduledTaskEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ScheduledTaskEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpScriptId;
            _tmpScriptId = _cursor.getString(_cursorIndexOfScriptId);
            final String _tmpWindowId;
            if (_cursor.isNull(_cursorIndexOfWindowId)) {
              _tmpWindowId = null;
            } else {
              _tmpWindowId = _cursor.getString(_cursorIndexOfWindowId);
            }
            final long _tmpIntervalMs;
            _tmpIntervalMs = _cursor.getLong(_cursorIndexOfIntervalMs);
            final boolean _tmpEnabled;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfEnabled);
            _tmpEnabled = _tmp != 0;
            final long _tmpNextRunAt;
            _tmpNextRunAt = _cursor.getLong(_cursorIndexOfNextRunAt);
            final Long _tmpLastRunAt;
            if (_cursor.isNull(_cursorIndexOfLastRunAt)) {
              _tmpLastRunAt = null;
            } else {
              _tmpLastRunAt = _cursor.getLong(_cursorIndexOfLastRunAt);
            }
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            _item = new ScheduledTaskEntity(_tmpId,_tmpScriptId,_tmpWindowId,_tmpIntervalMs,_tmpEnabled,_tmpNextRunAt,_tmpLastRunAt,_tmpCreatedAt);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
