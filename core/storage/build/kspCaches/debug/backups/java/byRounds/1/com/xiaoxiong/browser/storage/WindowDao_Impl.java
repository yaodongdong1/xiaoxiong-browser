package com.xiaoxiong.browser.storage;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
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
public final class WindowDao_Impl implements WindowDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<WindowEntity> __insertionAdapterOfWindowEntity;

  private final SharedSQLiteStatement __preparedStmtOfDelete;

  public WindowDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfWindowEntity = new EntityInsertionAdapter<WindowEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `windows` (`id`,`label`,`currentUrl`,`currentHtml`,`status`,`scriptId`,`lastRunAt`,`updatedAt`) VALUES (?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final WindowEntity entity) {
        statement.bindString(1, entity.getId());
        statement.bindString(2, entity.getLabel());
        statement.bindString(3, entity.getCurrentUrl());
        statement.bindString(4, entity.getCurrentHtml());
        statement.bindString(5, entity.getStatus());
        if (entity.getScriptId() == null) {
          statement.bindNull(6);
        } else {
          statement.bindString(6, entity.getScriptId());
        }
        statement.bindLong(7, entity.getLastRunAt());
        statement.bindLong(8, entity.getUpdatedAt());
      }
    };
    this.__preparedStmtOfDelete = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM windows WHERE id = ?";
        return _query;
      }
    };
  }

  @Override
  public Object upsert(final WindowEntity w, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfWindowEntity.insert(w);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object delete(final String id, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDelete.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, id);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDelete.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object list(final Continuation<? super List<WindowEntity>> $completion) {
    final String _sql = "SELECT * FROM windows ORDER BY updatedAt DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<WindowEntity>>() {
      @Override
      @NonNull
      public List<WindowEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfLabel = CursorUtil.getColumnIndexOrThrow(_cursor, "label");
          final int _cursorIndexOfCurrentUrl = CursorUtil.getColumnIndexOrThrow(_cursor, "currentUrl");
          final int _cursorIndexOfCurrentHtml = CursorUtil.getColumnIndexOrThrow(_cursor, "currentHtml");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfScriptId = CursorUtil.getColumnIndexOrThrow(_cursor, "scriptId");
          final int _cursorIndexOfLastRunAt = CursorUtil.getColumnIndexOrThrow(_cursor, "lastRunAt");
          final int _cursorIndexOfUpdatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "updatedAt");
          final List<WindowEntity> _result = new ArrayList<WindowEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final WindowEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpLabel;
            _tmpLabel = _cursor.getString(_cursorIndexOfLabel);
            final String _tmpCurrentUrl;
            _tmpCurrentUrl = _cursor.getString(_cursorIndexOfCurrentUrl);
            final String _tmpCurrentHtml;
            _tmpCurrentHtml = _cursor.getString(_cursorIndexOfCurrentHtml);
            final String _tmpStatus;
            _tmpStatus = _cursor.getString(_cursorIndexOfStatus);
            final String _tmpScriptId;
            if (_cursor.isNull(_cursorIndexOfScriptId)) {
              _tmpScriptId = null;
            } else {
              _tmpScriptId = _cursor.getString(_cursorIndexOfScriptId);
            }
            final long _tmpLastRunAt;
            _tmpLastRunAt = _cursor.getLong(_cursorIndexOfLastRunAt);
            final long _tmpUpdatedAt;
            _tmpUpdatedAt = _cursor.getLong(_cursorIndexOfUpdatedAt);
            _item = new WindowEntity(_tmpId,_tmpLabel,_tmpCurrentUrl,_tmpCurrentHtml,_tmpStatus,_tmpScriptId,_tmpLastRunAt,_tmpUpdatedAt);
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
