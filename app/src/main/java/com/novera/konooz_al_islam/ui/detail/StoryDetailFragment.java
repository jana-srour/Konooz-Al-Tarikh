package com.novera.konooz_al_islam.ui.detail;

import android.os.Bundle;
import android.os.Handler;
import android.speech.tts.TextToSpeech;
import android.text.Html;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.novera.konooz_al_islam.R;

import java.util.Locale;

public class StoryDetailFragment extends Fragment {

    private TextView titleTextView, contentTextView;
    private Button btnPlay, btnStop;
    private View[] audioBars;

    private TextToSpeech tts;
    private Handler barHandler;
    private Runnable barRunnable;
    private boolean isPlaying = false;

    private String storyText = "";

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {

        View root = inflater.inflate(R.layout.fragment_story_detail, container, false);

        // Views
        titleTextView = root.findViewById(R.id.storyDetailTitle);
        contentTextView = root.findViewById(R.id.storyDetailContent);
        btnPlay = root.findViewById(R.id.btnPlay);
        btnStop = root.findViewById(R.id.btnStop);

        audioBars = new View[]{
                root.findViewById(R.id.bar1),
                root.findViewById(R.id.bar2),
                root.findViewById(R.id.bar3),
                root.findViewById(R.id.bar4),
                root.findViewById(R.id.bar5)
        };

        // Story data
        Bundle args = getArguments();
        if (args != null) {
            String storyTitle = args.getString("title", "No Title");
            storyText = args.getString("content", "No Content");

            titleTextView.setText(storyTitle);
            contentTextView.setText(Html.fromHtml(storyText, Html.FROM_HTML_MODE_LEGACY));
        }

        // Initialize TTS
        tts = new TextToSpeech(getContext(), status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("ar")); // Arabic
                tts.setPitch(0.8f);               // deeper male-like voice
                tts.setSpeechRate(0.9f);          // slightly slower
            }
        });

        barHandler = new Handler();

        // Play button
        btnPlay.setOnClickListener(v -> {
            if (!isPlaying) {
                isPlaying = true;
                tts.speak(storyText, TextToSpeech.QUEUE_FLUSH, null, "StoryId");
                startBarAnimation();
            }
        });

        // Stop button
        btnStop.setOnClickListener(v -> {
            if (isPlaying) {
                tts.stop();
                isPlaying = false;
                resetBars();
            }
        });

        return root;
    }

    // Animate bars while TTS is playing
    private void startBarAnimation() {
        barRunnable = new Runnable() {
            @Override
            public void run() {
                if (isPlaying) {
                    for (View bar : audioBars) {
                        int newHeight = dpToPx(8 + (int)(Math.random() * 16)); // 8-24dp
                        bar.getLayoutParams().height = newHeight;
                        bar.requestLayout();
                    }
                    barHandler.postDelayed(this, 200);
                } else {
                    resetBars();
                }
            }
        };
        barHandler.post(barRunnable);
    }

    private void resetBars() {
        for (View bar : audioBars) {
            bar.getLayoutParams().height = dpToPx(8);
            bar.requestLayout();
        }
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    @Override
    public void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        if (barHandler != null && barRunnable != null) {
            barHandler.removeCallbacks(barRunnable);
        }
        super.onDestroy();
    }
}
