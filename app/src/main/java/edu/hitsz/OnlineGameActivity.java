package edu.hitsz;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import edu.hitsz.application.BaseGame;
import edu.hitsz.dao.GameDifficulty;
import edu.hitsz.music.MySoundPool;
import edu.hitsz.network.BattleClient;
import edu.hitsz.network.NetworkConfig;

/**
 * 实验五：双人联机对战页面。
 * 连接服务端 -> 等待匹配 -> 创建游戏 -> 实时同步分数 -> 双方结束后显示最终分数。
 */
public class OnlineGameActivity extends AppCompatActivity implements BattleClient.Listener {

    public static final String EXTRA_HOST = "online_host";
    public static final String EXTRA_PORT = "online_port";
    public static final String EXTRA_PLAYER_NAME = "online_player_name";

    private final Handler uiHandler = new Handler(Looper.getMainLooper(), this::handleMessage);

    private FrameLayout gameContainer;
    private TextView tvStatus;
    private TextView tvOpponentScore;
    private TextView tvLocalScore;
    private BattleClient battleClient;
    private BaseGame baseGame;
    private boolean gameStarted;
    private boolean endDialogShown;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_online_game);

        gameContainer = findViewById(R.id.game_container);
        tvStatus = findViewById(R.id.tv_online_status);
        tvOpponentScore = findViewById(R.id.tv_opponent_score);
        tvLocalScore = findViewById(R.id.tv_local_score);

        Intent intent = getIntent();
        String host = intent.getStringExtra(EXTRA_HOST);
        int port = intent.getIntExtra(EXTRA_PORT, NetworkConfig.DEFAULT_BATTLE_PORT);
        String playerName = intent.getStringExtra(EXTRA_PLAYER_NAME);
        if (host == null || host.trim().isEmpty()) {
            host = NetworkConfig.DEFAULT_HOST;
        }
        if (playerName == null || playerName.trim().isEmpty()) {
            playerName = getString(R.string.default_player_name);
        }

        battleClient = new BattleClient(host, port, playerName, this);
        battleClient.connect();
    }

    private boolean handleMessage(Message msg) {
        if (msg.what == BaseGame.MSG_SCORE_CHANGED) {
            if (battleClient != null) {
                battleClient.sendScore((int) msg.obj);
            }
            return true;
        }
        if (msg.what == BaseGame.MSG_GAME_OVER) {
            if (battleClient != null) {
                battleClient.sendGameOver((int) msg.obj);
            }
            setStatus(getString(R.string.online_you_dead));
            return true;
        }
        return false;
    }

    @Override
    public void onWaiting() {
        runOnUiThread(() -> setStatus(getString(R.string.online_waiting)));
    }

    @Override
    public void onMatchStart(int playerId, String opponentName, String difficulty) {
        runOnUiThread(() -> startGame(opponentName, difficulty));
    }

    private void startGame(String opponentName, String difficulty) {
        if (gameStarted || isFinishing() || isDestroyed()) {
            return;
        }
        gameStarted = true;
        GameDifficulty gameDifficulty = parseDifficulty(difficulty);
        setStatus(getString(R.string.online_playing, opponentName));
        tvOpponentScore.setText(getString(R.string.online_opponent_score_initial));
        tvLocalScore.setText(getString(R.string.online_local_score_initial));

        baseGame = new BaseGame(this, gameDifficulty);
        baseGame.setUiHandler(uiHandler);
        gameContainer.addView(baseGame, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
        battleClient.sendScore(0);
    }

    private GameDifficulty parseDifficulty(String value) {
        if (GameDifficulty.HARD.name().equals(value)) {
            return GameDifficulty.HARD;
        }
        if (GameDifficulty.EASY.name().equals(value)) {
            return GameDifficulty.EASY;
        }
        return GameDifficulty.NORMAL;
    }

    @Override
    public void onOpponentScore(int score) {
        runOnUiThread(() -> tvOpponentScore.setText(
                getString(R.string.online_opponent_score_format, score)));
    }

    @Override
    public void onOpponentGameOver(int score) {
        runOnUiThread(() -> {
            tvOpponentScore.setText(getString(R.string.online_opponent_score_format, score));
            setStatus(getString(R.string.online_opponent_dead));
        });
    }

    @Override
    public void onMatchEnd(int yourScore, int opponentScore, String opponentName, String result) {
        runOnUiThread(() -> {
            tvOpponentScore.setText(getString(R.string.online_opponent_score_format, opponentScore));
            showMatchEndDialog(yourScore, opponentScore, result);
        });
    }

    @Override
    public void onOpponentLeft(String message) {
        runOnUiThread(() -> showErrorDialog(message));
    }

    @Override
    public void onError(String message) {
        runOnUiThread(() -> showErrorDialog(message));
    }

    private void setStatus(String text) {
        if (tvStatus != null) {
            tvStatus.setText(text);
        }
    }

    private void showMatchEndDialog(int yourScore, int opponentScore, String result) {
        if (endDialogShown || isFinishing() || isDestroyed()) {
            return;
        }
        endDialogShown = true;
        String resultText;
        if ("WIN".equals(result)) {
            resultText = getString(R.string.online_result_win);
        } else if ("LOSE".equals(result)) {
            resultText = getString(R.string.online_result_lose);
        } else {
            resultText = getString(R.string.online_result_draw);
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.online_match_end_title)
                .setMessage(getString(R.string.online_match_end_message,
                        yourScore, opponentScore, resultText))
                .setCancelable(false)
                .setPositiveButton(R.string.rank_back, (dialog, which) -> finish())
                .show();
    }

    private void showErrorDialog(String message) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.online_error_title)
                .setMessage(message)
                .setPositiveButton(R.string.rank_back, (dialog, which) -> finish())
                .show();
    }

    @Override
    protected void onDestroy() {
        uiHandler.removeCallbacksAndMessages(null);
        if (battleClient != null) {
            battleClient.close();
        }
        if (gameStarted) {
            MySoundPool.getInstance(this).release();
        }
        super.onDestroy();
    }
}