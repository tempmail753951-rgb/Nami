package dev.sjaramillo.nemi.walk;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** Finished walks, kept in a small local database that is separate from the step totals. */
public final class WalkStore extends SQLiteOpenHelper {
    public WalkStore(Context context) {
        super(context, "nemi-walks", null, 1);
    }

    @Override public void onCreate(SQLiteDatabase database) {
        database.execSQL("CREATE TABLE walks (start_ms INTEGER PRIMARY KEY, duration_ms INTEGER NOT NULL, "
                + "distance_m REAL NOT NULL, steps INTEGER NOT NULL, kcal REAL NOT NULL)");
    }

    @Override public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        throw new IllegalStateException("Unsupported walk database upgrade from " + oldVersion + " to " + newVersion);
    }

    void insert(WalkSummary walk) {
        var values = new ContentValues();
        values.put("start_ms", walk.startMillis());
        values.put("duration_ms", walk.durationMillis());
        values.put("distance_m", walk.distanceMeters());
        values.put("steps", walk.steps());
        values.put("kcal", walk.kcal());
        getWritableDatabase().insertWithOnConflict("walks", null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    WalkSummary latest() {
        try (Cursor rows = getReadableDatabase().rawQuery(
                "SELECT start_ms, duration_ms, distance_m, steps, kcal FROM walks ORDER BY start_ms DESC LIMIT 1",
                null)) {
            return rows.moveToFirst() ? new WalkSummary(rows.getLong(0), rows.getLong(1), rows.getDouble(2),
                    rows.getLong(3), rows.getDouble(4)) : null;
        }
    }
}
