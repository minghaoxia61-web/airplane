package edu.hitsz;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import edu.hitsz.dao.GameDifficulty;
import edu.hitsz.dao.ScoreRecord;
import edu.hitsz.dao.ScoreRecordDao;
import edu.hitsz.dao.ScoreRecordDaoFactory;

/**
 * 实验四：排行榜页面。
 * ListView + BaseAdapter 负责展示，DAO 负责持久化。
 */
public class RankListActivity extends AppCompatActivity implements RankAdapter.OnDeleteClickListener {

    public static final String EXTRA_DIFFICULTY = "rank_difficulty";

    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private ScoreRecordDao scoreRecordDao;
    private RankAdapter adapter;
    private TextView tvEmpty;
    private GameDifficulty difficulty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rank);

        difficulty = readDifficulty(getIntent());
        scoreRecordDao = ScoreRecordDaoFactory.create(this, difficulty);

        TextView tvDifficulty = findViewById(R.id.tv_difficulty);
        tvDifficulty.setText(getString(R.string.rank_difficulty_format,
                difficultyLabel(difficulty)));

        tvEmpty = findViewById(R.id.tv_empty);
        ListView listView = findViewById(R.id.lv_rank);
        adapter = new RankAdapter(this, this);
        listView.setAdapter(adapter);

        Button btnBack = findViewById(R.id.btn_back);
        btnBack.setOnClickListener(v -> finish());
        Button btnAddRecord = findViewById(R.id.btn_add_record);
        btnAddRecord.setOnClickListener(v -> showAddRecordDialog());

        loadRecords();
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacksAndMessages(null);
        ioExecutor.shutdownNow();
        super.onDestroy();
    }

    private void loadRecords() {
        ioExecutor.execute(() -> {
            try {
                List<ScoreRecord> records = scoreRecordDao.findAllSortedByScoreDesc();
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    adapter.setData(records);
                    tvEmpty.setVisibility(records.isEmpty() ? View.VISIBLE : View.GONE);
                });
            } catch (RuntimeException e) {
                mainHandler.post(() -> Toast.makeText(
                        RankListActivity.this,
                        R.string.load_failed,
                        Toast.LENGTH_SHORT
                ).show());
            }
        });
    }

    private void showAddRecordDialog() {
        View dialogView = LayoutInflater.from(this)
                .inflate(R.layout.dialog_add_record, null);
        EditText etName = dialogView.findViewById(R.id.et_player_name);
        EditText etScore = dialogView.findViewById(R.id.et_score);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.rank_add_title)
                .setView(dialogView)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) {
                        name = getString(R.string.default_player_name);
                    }
                    int score;
                    try {
                        score = Integer.parseInt(etScore.getText().toString().trim());
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, R.string.invalid_score, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    dialog.dismiss();
                    insertRecord(name, score);
                }));
        dialog.show();
    }

    private void insertRecord(String name, int score) {
        ioExecutor.execute(() -> {
            try {
                scoreRecordDao.insert(name, score, LocalDateTime.now());
                mainHandler.post(this::loadRecords);
            } catch (RuntimeException e) {
                mainHandler.post(() -> Toast.makeText(
                        this,
                        R.string.record_save_failed,
                        Toast.LENGTH_SHORT
                ).show());
            }
        });
    }

    @Override
    public void onDelete(ScoreRecord record) {
        ioExecutor.execute(() -> {
            boolean deleted = scoreRecordDao.deleteById(record.getId());
            mainHandler.post(() -> {
                if (!deleted) {
                    Toast.makeText(this, R.string.delete_failed, Toast.LENGTH_SHORT).show();
                }
                loadRecords();
            });
        });
    }

    private static GameDifficulty readDifficulty(Intent intent) {
        String value = intent.getStringExtra(EXTRA_DIFFICULTY);
        if (GameDifficulty.NORMAL.name().equals(value)) {
            return GameDifficulty.NORMAL;
        }
        if (GameDifficulty.HARD.name().equals(value)) {
            return GameDifficulty.HARD;
        }
        return GameDifficulty.EASY;
    }

    private String difficultyLabel(GameDifficulty value) {
        switch (value) {
            case NORMAL:
                return getString(R.string.difficulty_normal);
            case HARD:
                return getString(R.string.difficulty_hard);
            case EASY:
            default:
                return getString(R.string.difficulty_easy);
        }
    }
}