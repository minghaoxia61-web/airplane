package edu.hitsz;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import edu.hitsz.application.BaseGame;
import edu.hitsz.dao.GameDifficulty;
import edu.hitsz.dao.ScoreRecordDao;
import edu.hitsz.dao.ScoreRecordDaoFactory;

/**
 * 实验三/四：游戏主界面 Activity。
 * 通过 Handler 接收游戏结束消息，实验四中保存成绩并进入排行榜。
 */
public class GameActivity extends AppCompatActivity {

    /** BaseGame 子线程发来的消息：游戏结束 */
    public static final int MSG_GAME_OVER = 1;
    public static final String EXTRA_DIFFICULTY = "difficulty";

    private BaseGame baseGame;
    private GameDifficulty difficulty;
    private ScoreRecordDao scoreRecordDao;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();

    /**
     * 主线程 Handler：接收 BaseGame（SurfaceView 绘制子线程）发送的消息。
     */
    @SuppressLint("HandlerLeak")
    private final Handler uiHandler = new Handler(Looper.getMainLooper()) {
        @Override
        public void handleMessage(Message msg) {
            if (msg.what == MSG_GAME_OVER) {
                showSaveScoreDialog((int) msg.obj);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent intent = getIntent();
        String difficultyName = intent.getStringExtra(EXTRA_DIFFICULTY);
        if (GameDifficulty.HARD.name().equals(difficultyName)) {
            difficulty = GameDifficulty.HARD;
        } else if (GameDifficulty.NORMAL.name().equals(difficultyName)) {
            difficulty = GameDifficulty.NORMAL;
        } else {
            difficulty = GameDifficulty.EASY;
        }
        scoreRecordDao = ScoreRecordDaoFactory.create(this, difficulty);

        baseGame = new BaseGame(this, difficulty);
        baseGame.setUiHandler(uiHandler);
        setContentView(baseGame);
    }

    private void showSaveScoreDialog(int score) {
        View dialogView = LayoutInflater.from(this)
                .inflate(R.layout.dialog_game_over, null);
        TextView tvScore = dialogView.findViewById(R.id.tv_game_over_score);
        EditText etName = dialogView.findViewById(R.id.et_player_name);
        tvScore.setText(getString(R.string.game_over_message, score));
        etName.setText(R.string.default_player_name);
        etName.selectAll();

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.game_over_title)
                .setView(dialogView)
                .setCancelable(false)
                .setNegativeButton(R.string.cancel, (d, which) -> openRankList())
                .setPositiveButton(R.string.save, null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) {
                        name = getString(R.string.default_player_name);
                    }
                    dialog.dismiss();
                    saveScoreAndOpenRank(name, score);
                }));
        dialog.show();
    }

    private void saveScoreAndOpenRank(String playerName, int score) {
        String finalName = playerName;
        ioExecutor.execute(() -> {
            try {
                scoreRecordDao.insert(finalName, score, LocalDateTime.now());
                runOnUiThread(this::openRankList);
            } catch (RuntimeException e) {
                runOnUiThread(() -> {
                    Toast.makeText(this, R.string.record_save_failed,
                            Toast.LENGTH_SHORT).show();
                    openRankList();
                });
            }
        });
    }

    private void openRankList() {
        Intent intent = new Intent(this, RankListActivity.class);
        intent.putExtra(RankListActivity.EXTRA_DIFFICULTY, difficulty.name());
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        uiHandler.removeCallbacksAndMessages(null);
        ioExecutor.shutdownNow();
        edu.hitsz.music.MySoundPool.getInstance(this).release();
    }
}