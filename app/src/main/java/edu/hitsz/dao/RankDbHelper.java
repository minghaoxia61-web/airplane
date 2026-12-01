package edu.hitsz.dao;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * 排行榜 SQLite 数据库帮助类。
 * 三个难度共用一个数据库，通过 difficulty 字段区分。
 */
public class RankDbHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "rank.db";
    public static final int DB_VERSION = 1;

    public static final String TABLE_NAME = "rank_records";
    public static final String COL_ID = "_id";
    public static final String COL_DIFFICULTY = "difficulty";
    public static final String COL_PLAYER_NAME = "player_name";
    public static final String COL_SCORE = "score";
    public static final String COL_RECORD_TIME = "record_time";

    public RankDbHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String createTable = "CREATE TABLE " + TABLE_NAME + " ("
                + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_DIFFICULTY + " TEXT NOT NULL, "
                + COL_PLAYER_NAME + " TEXT NOT NULL, "
                + COL_SCORE + " INTEGER NOT NULL, "
                + COL_RECORD_TIME + " TEXT NOT NULL)";
        db.execSQL(createTable);
        db.execSQL("CREATE INDEX idx_rank_difficulty_score ON "
                + TABLE_NAME + " (" + COL_DIFFICULTY + ", " + COL_SCORE + " DESC)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_NAME);
        onCreate(db);
    }
}