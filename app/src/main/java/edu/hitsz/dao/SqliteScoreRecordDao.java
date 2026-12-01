package edu.hitsz.dao;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * 基于 SQLite 的排行榜 DAO 实现。
 */
public class SqliteScoreRecordDao implements ScoreRecordDao {

    private final RankDbHelper dbHelper;
    private final GameDifficulty difficulty;

    public SqliteScoreRecordDao(Context context, GameDifficulty difficulty) {
        this.dbHelper = new RankDbHelper(context);
        this.difficulty = difficulty;
    }

    @Override
    public GameDifficulty getDifficulty() {
        return difficulty;
    }

    @Override
    public void insert(String playerName, int score, LocalDateTime recordTime) {
        ContentValues values = new ContentValues();
        values.put(RankDbHelper.COL_DIFFICULTY, difficulty.name());
        values.put(RankDbHelper.COL_PLAYER_NAME, playerName);
        values.put(RankDbHelper.COL_SCORE, score);
        values.put(RankDbHelper.COL_RECORD_TIME, recordTime.toString());
        dbHelper.getWritableDatabase().insertOrThrow(
                RankDbHelper.TABLE_NAME,
                null,
                values
        );
    }

    @Override
    public boolean deleteById(long id) {
        int rows = dbHelper.getWritableDatabase().delete(
                RankDbHelper.TABLE_NAME,
                RankDbHelper.COL_ID + "=? AND " + RankDbHelper.COL_DIFFICULTY + "=?",
                new String[]{String.valueOf(id), difficulty.name()}
        );
        return rows > 0;
    }

    @Override
    public List<ScoreRecord> findAllSortedByScoreDesc() {
        List<ScoreRecord> records = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String orderBy = RankDbHelper.COL_SCORE + " DESC, "
                + RankDbHelper.COL_RECORD_TIME + " DESC";
        try (Cursor cursor = db.query(
                RankDbHelper.TABLE_NAME,
                null,
                RankDbHelper.COL_DIFFICULTY + "=?",
                new String[]{difficulty.name()},
                null,
                null,
                orderBy
        )) {
            int idIndex = cursor.getColumnIndexOrThrow(RankDbHelper.COL_ID);
            int nameIndex = cursor.getColumnIndexOrThrow(RankDbHelper.COL_PLAYER_NAME);
            int scoreIndex = cursor.getColumnIndexOrThrow(RankDbHelper.COL_SCORE);
            int timeIndex = cursor.getColumnIndexOrThrow(RankDbHelper.COL_RECORD_TIME);
            while (cursor.moveToNext()) {
                String timeText = cursor.getString(timeIndex);
                LocalDateTime time;
                try {
                    time = LocalDateTime.parse(timeText);
                } catch (DateTimeParseException e) {
                    time = LocalDateTime.now();
                }
                records.add(new ScoreRecord(
                        cursor.getLong(idIndex),
                        cursor.getString(nameIndex),
                        cursor.getInt(scoreIndex),
                        time
                ));
            }
        }
        return records;
    }
}