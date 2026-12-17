package com.chessmaster.ai;

import android.app.*;
import android.os.*;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import android.content.*;
import android.net.Uri;

public class MainActivity extends Activity {

    EditText fenInput;
    Button analyzeButton;
    Button bestMoveButton;
    TextView resultView;

    // The on-device engine from ChessEngine.java. Pure Java, no network,
    // no external service — it just searches the FEN you give it.
    ChessEngine engine = new ChessEngine();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(1);
        layout.setPadding(35, 45, 35, 35);
        layout.setBackgroundColor(Color.rgb(20, 25, 35));

        TextView title = new TextView(this);
        title.setText("CHESS MASTER AI");
        title.setTextSize(25);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);

        TextView subtitle = new TextView(this);
        subtitle.setText("Chess Position Analyzer");
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setGravity(Gravity.CENTER);

        fenInput = new EditText(this);
        fenInput.setHint("Enter FEN position");
        fenInput.setTextColor(Color.WHITE);
        fenInput.setHintTextColor(Color.GRAY);

        analyzeButton = new Button(this);
        analyzeButton.setText("ANALYZE ON LICHESS");

        bestMoveButton = new Button(this);
        bestMoveButton.setText("SUGGEST BEST MOVE (ON-DEVICE)");

        resultView = new TextView(this);
        resultView.setTextColor(Color.WHITE);
        resultView.setPadding(0, 30, 0, 0);
        resultView.setGravity(Gravity.CENTER);
        resultView.setTextSize(16);

        analyzeButton.setOnClickListener(v -> {
            String fen = fenInput.getText().toString().trim();

            if (fen.isEmpty()) {
                Toast.makeText(this, "Enter a FEN position", Toast.LENGTH_SHORT).show();
                return;
            }

            try {
                String url = "https://lichess.org/analysis/standard/" + Uri.encode(fen);
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                startActivity(intent);
            } catch (Exception e) {
                Toast.makeText(this, "Could not open analysis", Toast.LENGTH_SHORT).show();
            }
        });

        bestMoveButton.setOnClickListener(v -> {
            String fen = fenInput.getText().toString().trim();
            if (fen.isEmpty()) {
                Toast.makeText(this, "Enter a FEN position", Toast.LENGTH_SHORT).show();
                return;
            }

            // Run the search off the UI thread so the app doesn't freeze.
            bestMoveButton.setEnabled(false);
            resultView.setText("Thinking...");

            final int searchDepth = 3; // ~instant; raise to 4 for slightly stronger, slower play

            new Thread(() -> {
                String message;
                try {
                    engine.loadFEN(fen);
                    if (engine.isGameOver()) {
                        message = engine.isInCheck() ? "Checkmate on the board." : "Stalemate on the board.";
                    } else {
                        ChessEngine.Move best = engine.findBestMove(searchDepth);
                        message = (best != null)
                            ? "Suggested move: " + best.toUCI()
                            : "No legal move found.";
                    }
                } catch (Exception e) {
                    message = "Could not read that FEN — check the format.";
                }
                final String finalMessage = message;
                runOnUiThread(() -> {
                    resultView.setText(finalMessage);
                    bestMoveButton.setEnabled(true);
                });
            }).start();
        });

        layout.addView(title);
        layout.addView(subtitle);
        layout.addView(fenInput);
        layout.addView(analyzeButton);
        layout.addView(bestMoveButton);
        layout.addView(resultView);

        setContentView(layout);
    }
}
