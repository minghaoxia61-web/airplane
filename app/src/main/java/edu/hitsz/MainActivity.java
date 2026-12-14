package edu.hitsz;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import edu.hitsz.dao.GameDifficulty;

/**
 * 实验三：难度选择页面（主界面）
 * 采用 XML 静态布局（res/layout/activity_menu.xml）+ 控件基于监听的事件处理
 * 音乐开关状态通过 SharedPreferences 持久化，由 MyMediaPlayer 统一管理
 */
public class MainActivity extends AppCompatActivity {

    private edu.hitsz.music.MyMediaPlayer musicManager;
    private android.widget.Switch musicSwitch;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_menu);

        musicManager = edu.hitsz.music.MyMediaPlayer.getInstance(this);

        // 音乐开关：基于监听的事件处理（匿名内部类方式）
        musicSwitch = findViewById(R.id.switch_music);
        musicSwitch.setChecked(musicManager.isMusicOn());
        musicSwitch.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                musicManager.setMusicOn(isChecked);
            }
        });

        // 难度选择按钮：基于监听的事件处理（匿名内部类方式），
        // 通过 Intent 携带难度参数跳转到 GameActivity
        android.widget.Button btnEasy = findViewById(R.id.btn_easy);
        android.widget.Button btnNormal = findViewById(R.id.btn_normal);
        android.widget.Button btnHard = findViewById(R.id.btn_hard);

        android.view.View.OnClickListener launchListener = new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                Intent intent = new Intent(MainActivity.this, GameActivity.class);
                int id = v.getId();
                if (id == R.id.btn_easy) {
                    intent.putExtra(GameActivity.EXTRA_DIFFICULTY, GameDifficulty.EASY.name());
                } else if (id == R.id.btn_normal) {
                    intent.putExtra(GameActivity.EXTRA_DIFFICULTY, GameDifficulty.NORMAL.name());
                } else if (id == R.id.btn_hard) {
                    intent.putExtra(GameActivity.EXTRA_DIFFICULTY, GameDifficulty.HARD.name());
                }
                startActivity(intent);
            }
        };
        btnEasy.setOnClickListener(launchListener);
        btnNormal.setOnClickListener(launchListener);
        btnHard.setOnClickListener(launchListener);

        android.widget.Button btnRank = findViewById(R.id.btn_rank);
        btnRank.setOnClickListener(v -> showRankDifficultyDialog());

        android.widget.Button btnOnline = findViewById(R.id.btn_online_game);
        btnOnline.setOnClickListener(v -> showOnlineSetupDialog());

        android.widget.Button btnCloud = findViewById(R.id.btn_cloud_rank);
        btnCloud.setOnClickListener(v ->
                startActivity(new android.content.Intent(this, CloudRankActivity.class)));
    }

    private void showRankDifficultyDialog() {
        final GameDifficulty[] difficulties = {
                GameDifficulty.EASY,
                GameDifficulty.NORMAL,
                GameDifficulty.HARD
        };
        final String[] labels = {
                getString(R.string.difficulty_easy),
                getString(R.string.difficulty_normal),
                getString(R.string.difficulty_hard)
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.rank_select_difficulty)
                .setItems(labels, (dialog, which) -> {
                    Intent intent = new Intent(this, RankListActivity.class);
                    intent.putExtra(RankListActivity.EXTRA_DIFFICULTY,
                            difficulties[which].name());
                    startActivity(intent);
                })
                .show();
    }
    private void showOnlineSetupDialog() {
        View view = LayoutInflater.from(this)
                .inflate(R.layout.dialog_online_setup, null);
        EditText etHost = view.findViewById(R.id.et_server_host);
        EditText etPort = view.findViewById(R.id.et_server_port);
        EditText etName = view.findViewById(R.id.et_player_name);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.online_battle)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.connect, null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String host = etHost.getText().toString().trim();
                    if (host.isEmpty()) {
                        Toast.makeText(this, R.string.invalid_server_host,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    int port;
                    try {
                        port = Integer.parseInt(etPort.getText().toString().trim());
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, R.string.invalid_server_port,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (port <= 0 || port > 65535) {
                        Toast.makeText(this, R.string.invalid_server_port,
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) {
                        name = getString(R.string.default_player_name);
                    }
                    Intent intent = new Intent(this, OnlineGameActivity.class);
                    intent.putExtra(OnlineGameActivity.EXTRA_HOST, host);
                    intent.putExtra(OnlineGameActivity.EXTRA_PORT, port);
                    intent.putExtra(OnlineGameActivity.EXTRA_PLAYER_NAME, name);
                    dialog.dismiss();
                    startActivity(intent);
                }));
        dialog.show();
    }

}
