package com.nammashaale;

import android.database.Cursor;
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
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class AssetDao_Impl implements AssetDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<Asset> __insertionAdapterOfAsset;

  private final EntityDeletionOrUpdateAdapter<Asset> __deletionAdapterOfAsset;

  private final EntityDeletionOrUpdateAdapter<Asset> __updateAdapterOfAsset;

  public AssetDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfAsset = new EntityInsertionAdapter<Asset>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `assets` (`serial`,`name`,`category`,`status`,`specificIssue`,`technician`,`eta`) VALUES (?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final Asset entity) {
        if (entity.getSerial() == null) {
          statement.bindNull(1);
        } else {
          statement.bindString(1, entity.getSerial());
        }
        if (entity.getName() == null) {
          statement.bindNull(2);
        } else {
          statement.bindString(2, entity.getName());
        }
        if (entity.getCategory() == null) {
          statement.bindNull(3);
        } else {
          statement.bindString(3, entity.getCategory());
        }
        if (entity.getStatus() == null) {
          statement.bindNull(4);
        } else {
          statement.bindString(4, entity.getStatus());
        }
        if (entity.getSpecificIssue() == null) {
          statement.bindNull(5);
        } else {
          statement.bindString(5, entity.getSpecificIssue());
        }
        if (entity.getTechnician() == null) {
          statement.bindNull(6);
        } else {
          statement.bindString(6, entity.getTechnician());
        }
        if (entity.getEta() == null) {
          statement.bindNull(7);
        } else {
          statement.bindString(7, entity.getEta());
        }
      }
    };
    this.__deletionAdapterOfAsset = new EntityDeletionOrUpdateAdapter<Asset>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "DELETE FROM `assets` WHERE `serial` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final Asset entity) {
        if (entity.getSerial() == null) {
          statement.bindNull(1);
        } else {
          statement.bindString(1, entity.getSerial());
        }
      }
    };
    this.__updateAdapterOfAsset = new EntityDeletionOrUpdateAdapter<Asset>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "UPDATE OR ABORT `assets` SET `serial` = ?,`name` = ?,`category` = ?,`status` = ?,`specificIssue` = ?,`technician` = ?,`eta` = ? WHERE `serial` = ?";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final Asset entity) {
        if (entity.getSerial() == null) {
          statement.bindNull(1);
        } else {
          statement.bindString(1, entity.getSerial());
        }
        if (entity.getName() == null) {
          statement.bindNull(2);
        } else {
          statement.bindString(2, entity.getName());
        }
        if (entity.getCategory() == null) {
          statement.bindNull(3);
        } else {
          statement.bindString(3, entity.getCategory());
        }
        if (entity.getStatus() == null) {
          statement.bindNull(4);
        } else {
          statement.bindString(4, entity.getStatus());
        }
        if (entity.getSpecificIssue() == null) {
          statement.bindNull(5);
        } else {
          statement.bindString(5, entity.getSpecificIssue());
        }
        if (entity.getTechnician() == null) {
          statement.bindNull(6);
        } else {
          statement.bindString(6, entity.getTechnician());
        }
        if (entity.getEta() == null) {
          statement.bindNull(7);
        } else {
          statement.bindString(7, entity.getEta());
        }
        if (entity.getSerial() == null) {
          statement.bindNull(8);
        } else {
          statement.bindString(8, entity.getSerial());
        }
      }
    };
  }

  @Override
  public Object insertAsset(final Asset asset, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfAsset.insert(asset);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteAsset(final Asset asset, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __deletionAdapterOfAsset.handle(asset);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object updateAsset(final Asset asset, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __updateAdapterOfAsset.handle(asset);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<Asset>> getAllAssets() {
    final String _sql = "SELECT * FROM assets";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"assets"}, new Callable<List<Asset>>() {
      @Override
      @NonNull
      public List<Asset> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfSerial = CursorUtil.getColumnIndexOrThrow(_cursor, "serial");
          final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
          final int _cursorIndexOfCategory = CursorUtil.getColumnIndexOrThrow(_cursor, "category");
          final int _cursorIndexOfStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "status");
          final int _cursorIndexOfSpecificIssue = CursorUtil.getColumnIndexOrThrow(_cursor, "specificIssue");
          final int _cursorIndexOfTechnician = CursorUtil.getColumnIndexOrThrow(_cursor, "technician");
          final int _cursorIndexOfEta = CursorUtil.getColumnIndexOrThrow(_cursor, "eta");
          final List<Asset> _result = new ArrayList<Asset>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final Asset _item;
            final String _tmpSerial;
            if (_cursor.isNull(_cursorIndexOfSerial)) {
              _tmpSerial = null;
            } else {
              _tmpSerial = _cursor.getString(_cursorIndexOfSerial);
            }
            final String _tmpName;
            if (_cursor.isNull(_cursorIndexOfName)) {
              _tmpName = null;
            } else {
              _tmpName = _cursor.getString(_cursorIndexOfName);
            }
            final String _tmpCategory;
            if (_cursor.isNull(_cursorIndexOfCategory)) {
              _tmpCategory = null;
            } else {
              _tmpCategory = _cursor.getString(_cursorIndexOfCategory);
            }
            final String _tmpStatus;
            if (_cursor.isNull(_cursorIndexOfStatus)) {
              _tmpStatus = null;
            } else {
              _tmpStatus = _cursor.getString(_cursorIndexOfStatus);
            }
            final String _tmpSpecificIssue;
            if (_cursor.isNull(_cursorIndexOfSpecificIssue)) {
              _tmpSpecificIssue = null;
            } else {
              _tmpSpecificIssue = _cursor.getString(_cursorIndexOfSpecificIssue);
            }
            final String _tmpTechnician;
            if (_cursor.isNull(_cursorIndexOfTechnician)) {
              _tmpTechnician = null;
            } else {
              _tmpTechnician = _cursor.getString(_cursorIndexOfTechnician);
            }
            final String _tmpEta;
            if (_cursor.isNull(_cursorIndexOfEta)) {
              _tmpEta = null;
            } else {
              _tmpEta = _cursor.getString(_cursorIndexOfEta);
            }
            _item = new Asset(_tmpSerial,_tmpName,_tmpCategory,_tmpStatus,_tmpSpecificIssue,_tmpTechnician,_tmpEta);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
