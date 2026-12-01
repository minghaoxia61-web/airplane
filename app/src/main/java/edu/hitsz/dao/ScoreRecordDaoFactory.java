package edu.hitsz.dao;

import android.content.Context;

/**
 * 统一创建排行榜 DAO。界面层只依赖 ScoreRecordDao 接口，
 * 切换到 SQLite 时无需修改 Activity 和 Adapter。
 */
public final class ScoreRecordDaoFactory {

    public enum StorageType {
        FILE,
        SQLITE
    }

    private ScoreRecordDaoFactory() {
    }

    public static ScoreRecordDao create(Context context, GameDifficulty difficulty) {
        return create(context, difficulty, StorageType.SQLITE);
    }

    public static ScoreRecordDao create(
            Context context,
            GameDifficulty difficulty,
            StorageType storageType
    ) {
        if (storageType == StorageType.FILE) {
            return new ScoreRecordDaoImpl(context, difficulty);
        }
        return new SqliteScoreRecordDao(context, difficulty);
    }
}