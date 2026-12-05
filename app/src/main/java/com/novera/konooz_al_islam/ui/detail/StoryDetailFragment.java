package com.novera.konooz_al_islam.ui.detail;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.Html;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.slider.Slider;
import com.novera.konooz_al_islam.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class StoryDetailFragment extends Fragment {

    private TextView titleTextView;
    private TextView contentTextView;
    private TextView tvAudioStatus;
    private TextView tvElapsedTime;
    private TextView tvTotalTime;
    private MaterialButton btnPlayPause;
    private MaterialButton btnStop;
    private MaterialButton btnRewind10;
    private MaterialButton btnForward10;
    private MaterialButton btnSpeed;
    private MaterialButton btnFontPlus;
    private MaterialButton btnFontMinus;
    private Slider audioSlider;
    private ShapeableImageView storyHeroImage;
    private View[] audioBars;

    private TextToSpeech tts;
    private boolean ttsReady = false;
    private volatile boolean viewDestroyed = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable tickerRunnable;
    private Runnable barRunnable;

    private final List<String> segments = new ArrayList<>();
    private double[] segmentStartSec = new double[0];
    private double[] segmentDurationsSec = new double[0];
    private double totalDurationSec = 0.0;
    private double currentPositionSec = 0.0;
    private int currentSegmentIndex = 0;

    private boolean isPlaying = false;
    private boolean isPaused = false;
    private boolean userScrubbing = false;
    private long activeSessionId = 0L;

    private final float[] speedOptions = {0.75f, 1.0f, 1.25f, 1.5f, 1.75f};
    private final String[] speedLabels = {"0.75x", "1.0x", "1.25x", "1.5x", "1.75x"};
    private int speedIndex = 1;
    private float currentFontSp = 19f;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        viewDestroyed = false;
        View root = inflater.inflate(R.layout.fragment_story_detail, container, false);

        titleTextView = root.findViewById(R.id.storyDetailTitle);
        contentTextView = root.findViewById(R.id.storyDetailContent);
        tvAudioStatus = root.findViewById(R.id.tvAudioStatus);
        tvElapsedTime = root.findViewById(R.id.tvElapsedTime);
        tvTotalTime = root.findViewById(R.id.tvTotalTime);
        btnPlayPause = root.findViewById(R.id.btnPlayPause);
        btnStop = root.findViewById(R.id.btnStop);
        btnRewind10 = root.findViewById(R.id.btnRewind10);
        btnForward10 = root.findViewById(R.id.btnForward10);
        btnSpeed = root.findViewById(R.id.btnSpeed);
        btnFontPlus = root.findViewById(R.id.btnFontPlus);
        btnFontMinus = root.findViewById(R.id.btnFontMinus);
        audioSlider = root.findViewById(R.id.audioSlider);
        storyHeroImage = root.findViewById(R.id.storyHeroImage);

        audioBars = new View[]{
                root.findViewById(R.id.bar1),
                root.findViewById(R.id.bar2),
                root.findViewById(R.id.bar3),
                root.findViewById(R.id.bar4),
                root.findViewById(R.id.bar5)
        };

        Bundle args = getArguments();
        String storyTitle = args != null ? args.getString("title", "بدون عنوان") : "بدون عنوان";
        String rawStory = args != null ? args.getString("content", "") : "";
        String imageUrl = args != null ? args.getString("imageUrl", "") : "";

        titleTextView.setText(storyTitle);
        CharSequence formattedHtml = formatStoryHtml(rawStory);
        contentTextView.setText(formattedHtml);

        if (!TextUtils.isEmpty(imageUrl) && (imageUrl.startsWith("http://") || imageUrl.startsWith("https://"))) {
            storyHeroImage.setVisibility(View.VISIBLE);
            Glide.with(this)
                    .load(imageUrl)
                    .centerCrop()
                    .into(storyHeroImage);
        } else {
            storyHeroImage.setVisibility(View.GONE);
        }

        String plainText = formattedHtml.toString().replaceAll("\\s+", " ").trim();
        buildSpeechSegments(plainText);
        audioSlider.setEnabled(!segments.isEmpty());
        recalculateTimeline();
        updatePlayerUi();

        initTextToSpeech();
        setupControls();

        return root;
    }

    private CharSequence formatStoryHtml(String rawStory) {
        if (TextUtils.isEmpty(rawStory)) return "";
        String lower = rawStory.toLowerCase(Locale.US);
        boolean hasHtmlTags = lower.contains("<br") || lower.contains("<p")
                || lower.contains("<div") || lower.contains("<b") || lower.contains("<h");
        String prepared = hasHtmlTags ? rawStory : rawStory.replace("\n", "<br/>");
        return Html.fromHtml(prepared, Html.FROM_HTML_MODE_LEGACY);
    }

    private void initTextToSpeech() {
        tts = new TextToSpeech(requireContext().getApplicationContext(), status -> {
            if (viewDestroyed || !isAdded()) {
                if (tts != null) {
                    tts.shutdown();
                    tts = null;
                }
                return;
            }
            if (status == TextToSpeech.SUCCESS) {
                int langResult = tts.setLanguage(new Locale("ar"));
                if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setLanguage(Locale.getDefault());
                }
                tts.setPitch(0.95f);
                tts.setSpeechRate(speedOptions[speedIndex]);
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override
                    public void onStart(String utteranceId) {
                    }

                    @Override
                    public void onDone(String utteranceId) {
                        handler.post(() -> handleUtteranceDone(utteranceId));
                    }

                    @Override
                    public void onError(String utteranceId) {
                        handler.post(() -> handleUtteranceError(utteranceId));
                    }
                });
                ttsReady = true;
            } else {
                tvAudioStatus.setText("محرك الصوت غير متاح");
            }
        });
    }

    private void setupControls() {
        btnSpeed.setText(speedLabels[speedIndex]);
        btnSpeed.setOnClickListener(v -> {
            speedIndex = (speedIndex + 1) % speedOptions.length;
            float rate = speedOptions[speedIndex];
            btnSpeed.setText(speedLabels[speedIndex]);
            if (ttsReady && tts != null) {
                tts.setSpeechRate(rate);
            }
            double progressRatio = totalDurationSec > 0 ? (currentPositionSec / totalDurationSec) : 0.0;
            recalculateTimeline();
            currentPositionSec = progressRatio * totalDurationSec;
            updatePlayerUi();
            if (isPlaying) {
                speakFromCurrentSegment();
            }
        });

        btnPlayPause.setOnClickListener(v -> {
            if (!ttsReady || segments.isEmpty()) {
                Toast.makeText(requireContext(), "جاري تجهيز القارئ الصوتي...", Toast.LENGTH_SHORT).show();
                return;
            }
            if (isPlaying) {
                pauseAudio();
            } else {
                playOrResumeAudio();
            }
        });

        btnStop.setOnClickListener(v -> stopAudio());
        btnRewind10.setOnClickListener(v -> skipSeconds(-10.0));
        btnForward10.setOnClickListener(v -> skipSeconds(10.0));

        audioSlider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override
            public void onStartTrackingTouch(@NonNull Slider slider) {
                userScrubbing = true;
            }

            @Override
            public void onStopTrackingTouch(@NonNull Slider slider) {
                userScrubbing = false;
                if (segments.isEmpty()) return;
                float pct = slider.getValue() / 100f;
                double targetSec = pct * totalDurationSec;
                seekToTimeSeconds(targetSec);
            }
        });

        btnFontPlus.setOnClickListener(v -> {
            if (currentFontSp < 28f) {
                currentFontSp += 2f;
                contentTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, currentFontSp);
            }
        });

        btnFontMinus.setOnClickListener(v -> {
            if (currentFontSp > 15f) {
                currentFontSp -= 2f;
                contentTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, currentFontSp);
            }
        });
    }

    private void buildSpeechSegments(String plainText) {
        segments.clear();
        if (TextUtils.isEmpty(plainText)) return;

        String[] sentences = plainText.split("(?<=[.،؛؟!\\n])\\s*");
        StringBuilder currentChunk = new StringBuilder();
        for (String sentence : sentences) {
            String trimmed = sentence.trim();
            if (trimmed.isEmpty()) continue;

            if (currentChunk.length() + trimmed.length() > 170 && currentChunk.length() > 0) {
                segments.add(currentChunk.toString().trim());
                currentChunk.setLength(0);
            }
            if (trimmed.length() > 220) {
                String[] words = trimmed.split("\\s+");
                for (String w : words) {
                    if (currentChunk.length() + w.length() + 1 > 170 && currentChunk.length() > 0) {
                        segments.add(currentChunk.toString().trim());
                        currentChunk.setLength(0);
                    }
                    if (currentChunk.length() > 0) currentChunk.append(' ');
                    currentChunk.append(w);
                }
            } else {
                if (currentChunk.length() > 0) currentChunk.append(' ');
                currentChunk.append(trimmed);
            }
        }
        if (currentChunk.length() > 0) {
            segments.add(currentChunk.toString().trim());
        }
    }

    private void recalculateTimeline() {
        int n = segments.size();
        segmentStartSec = new double[n];
        segmentDurationsSec = new double[n];
        double rate = speedOptions[speedIndex];
        double wordsPerSecond = 2.15 * rate;

        double acc = 0.0;
        for (int i = 0; i < n; i++) {
            String seg = segments.get(i);
            int words = Math.max(1, seg.split("\\s+").length);
            double dur = Math.max(2.0, words / wordsPerSecond);
            segmentStartSec[i] = acc;
            segmentDurationsSec[i] = dur;
            acc += dur;
        }
        totalDurationSec = acc;
    }

    private void playOrResumeAudio() {
        if (segments.isEmpty()) return;
        if (currentSegmentIndex >= segments.size()) {
            currentSegmentIndex = 0;
            currentPositionSec = 0.0;
        }
        isPlaying = true;
        isPaused = false;
        speakFromCurrentSegment();
        startTickerAndBars();
        updatePlayerUi();
    }

    private void pauseAudio() {
        activeSessionId++;
        isPlaying = false;
        isPaused = true;
        if (tts != null) {
            tts.stop();
        }
        stopTickerAndBars();
        updatePlayerUi();
    }

    private void stopAudio() {
        activeSessionId++;
        isPlaying = false;
        isPaused = false;
        currentSegmentIndex = 0;
        currentPositionSec = 0.0;
        if (tts != null) {
            tts.stop();
        }
        stopTickerAndBars();
        updatePlayerUi();
    }

    private void skipSeconds(double deltaSec) {
        if (segments.isEmpty()) return;
        double targetSec = Math.max(0.0, Math.min(totalDurationSec, currentPositionSec + deltaSec));
        int newIdx = findSegmentIndexForTime(targetSec);

        if (deltaSec < 0 && newIdx == currentSegmentIndex && currentSegmentIndex > 0) {
            newIdx = currentSegmentIndex - 1;
            targetSec = segmentStartSec[newIdx];
        } else if (deltaSec > 0 && newIdx == currentSegmentIndex && currentSegmentIndex < segments.size() - 1) {
            newIdx = currentSegmentIndex + 1;
            targetSec = segmentStartSec[newIdx];
        }

        currentSegmentIndex = newIdx;
        currentPositionSec = targetSec;
        updatePlayerUi();
        if (isPlaying) {
            speakFromCurrentSegment();
        }
    }

    private void seekToTimeSeconds(double targetSec) {
        if (segments.isEmpty()) return;
        double clamped = Math.max(0.0, Math.min(totalDurationSec, targetSec));
        currentSegmentIndex = findSegmentIndexForTime(clamped);
        currentPositionSec = segmentStartSec[currentSegmentIndex];
        updatePlayerUi();
        if (isPlaying) {
            speakFromCurrentSegment();
        }
    }

    private int findSegmentIndexForTime(double timeSec) {
        for (int i = 0; i < segmentStartSec.length; i++) {
            if (timeSec < segmentStartSec[i] + segmentDurationsSec[i]) {
                return i;
            }
        }
        return Math.max(0, segmentStartSec.length - 1);
    }

    private void speakFromCurrentSegment() {
        if (!ttsReady || tts == null || currentSegmentIndex >= segments.size()) return;
        activeSessionId++;
        final long session = activeSessionId;
        String utteranceId = "seg_" + session + "_" + currentSegmentIndex;
        currentPositionSec = segmentStartSec[currentSegmentIndex];
        tts.speak(segments.get(currentSegmentIndex), TextToSpeech.QUEUE_FLUSH, null, utteranceId);
    }

    private void handleUtteranceDone(String utteranceId) {
        if (viewDestroyed || !isAdded() || !isPlaying) return;
        String expected = "seg_" + activeSessionId + "_" + currentSegmentIndex;
        if (!expected.equals(utteranceId)) return;

        currentSegmentIndex++;
        if (currentSegmentIndex < segments.size()) {
            speakFromCurrentSegment();
            updatePlayerUi();
        } else {
            stopAudio();
            tvAudioStatus.setText("اكتملت القراءة");
        }
    }

    private void handleUtteranceError(String utteranceId) {
        if (viewDestroyed || !isAdded()) return;
        String expected = "seg_" + activeSessionId + "_" + currentSegmentIndex;
        if (expected.equals(utteranceId) && isPlaying) {
            pauseAudio();
            tvAudioStatus.setText("تعذرت القراءة الصوتية");
        }
    }

    private void startTickerAndBars() {
        stopTickerAndBars();
        tickerRunnable = new Runnable() {
            @Override
            public void run() {
                if (viewDestroyed || !isAdded() || !isPlaying) return;
                if (currentSegmentIndex < segments.size()) {
                    double segEnd = segmentStartSec[currentSegmentIndex] + segmentDurationsSec[currentSegmentIndex];
                    currentPositionSec = Math.min(segEnd, currentPositionSec + 0.4);
                }
                if (!userScrubbing) {
                    updateTimeAndSlider();
                }
                handler.postDelayed(this, 400);
            }
        };
        handler.post(tickerRunnable);

        barRunnable = new Runnable() {
            @Override
            public void run() {
                if (viewDestroyed || !isAdded() || !isPlaying) return;
                for (View bar : audioBars) {
                    int heightDp = 6 + (int) (Math.random() * 16);
                    ViewGroup.LayoutParams lp = bar.getLayoutParams();
                    lp.height = dpToPx(heightDp);
                    bar.setLayoutParams(lp);
                }
                handler.postDelayed(this, 160);
            }
        };
        handler.post(barRunnable);
    }

    private void stopTickerAndBars() {
        if (tickerRunnable != null) {
            handler.removeCallbacks(tickerRunnable);
        }
        if (barRunnable != null) {
            handler.removeCallbacks(barRunnable);
        }
        resetBars();
    }

    private void resetBars() {
        if (audioBars == null || viewDestroyed || !isAdded()) return;
        int[] restingDp = {6, 10, 14, 10, 6};
        for (int i = 0; i < audioBars.length; i++) {
            ViewGroup.LayoutParams lp = audioBars[i].getLayoutParams();
            lp.height = dpToPx(restingDp[i]);
            audioBars[i].setLayoutParams(lp);
        }
    }

    private void updatePlayerUi() {
        if (viewDestroyed || !isAdded()) return;
        if (isPlaying) {
            btnPlayPause.setIconResource(R.drawable.ic_pause_24);
            tvAudioStatus.setText("جاري القراءة الصوتية");
        } else if (isPaused) {
            btnPlayPause.setIconResource(R.drawable.ic_play_arrow_24);
            tvAudioStatus.setText("متوقف مؤقتاً");
        } else {
            btnPlayPause.setIconResource(R.drawable.ic_play_arrow_24);
            tvAudioStatus.setText("جاهز للاستماع");
        }
        updateTimeAndSlider();
    }

    private void updateTimeAndSlider() {
        tvElapsedTime.setText(formatSeconds(currentPositionSec));
        tvTotalTime.setText(formatSeconds(totalDurationSec));
        if (totalDurationSec > 0) {
            float pct = (float) ((currentPositionSec / totalDurationSec) * 100.0);
            if (Float.isNaN(pct) || Float.isInfinite(pct)) pct = 0f;
            audioSlider.setValue(Math.max(0f, Math.min(100f, pct)));
        } else {
            audioSlider.setValue(0f);
        }
    }

    private String formatSeconds(double seconds) {
        int total = Math.max(0, (int) Math.round(seconds));
        int mins = total / 60;
        int secs = total % 60;
        return String.format(Locale.US, "%02d:%02d", mins, secs);
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    @Override
    public void onDestroyView() {
        viewDestroyed = true;
        activeSessionId++;
        isPlaying = false;
        stopTickerAndBars();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        super.onDestroyView();
    }
}
