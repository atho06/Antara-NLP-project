package com.antara.app;

import android.app.AlarmManager;
import android.app.DatePickerDialog;
import android.app.PendingIntent;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.antara.app.adapters.ChatAdapter;
import com.antara.app.data.AntaraDatabaseHelper;
import com.antara.app.data.CloudSyncManager;
import com.antara.app.data.DraftSessionManager;
import com.antara.app.data.SessionManager;
import com.antara.app.models.ChatMessage;
import com.antara.app.nlp.ConversationalEngine;
import com.antara.app.nlp.CrisisClassifier;
import com.antara.app.nlp.LlmChatService;
import com.antara.app.nlp.NLPEmotionAnalyzer;
import com.antara.app.nlp.QuestionBank;
import com.antara.app.utils.CycleTrackerHelper;
import com.antara.app.utils.EmergencyContactHelper;
import com.antara.app.utils.GroundingExerciseHelper;
import com.antara.app.utils.NetworkHelper;
import com.antara.app.utils.PersonaHelper;
import com.antara.app.utils.SubscriptionHelper;
import com.antara.app.utils.ThemeHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChatActivity extends AppCompatActivity {

    private TextView tvTimer, tvCategory, tvOptionsLabel;
    private Button btnFinish, btnSend;
    private ProgressBar pbTimer;
    private RecyclerView rvChat;
    private EditText etInput;
    private View layoutOptionsContainer;
    private HorizontalScrollView scrollOptions;
    private LinearLayout layoutOptions;

    private List<ChatMessage> messageList;
    private ChatAdapter chatAdapter;
    private Set<String> askedQuestions;
    private List<String> emotionsLog;
    private int turnCount = 0;
    private Set<String> previousTopics;

    // Safe Space De-Escalation State Machine
    private boolean inSafetyHoldMode = false;
    private int safetySupportStep = 0;

    // Interruption / Abrupt Exit Resumption State
    private boolean isResumingInterruptionCheckIn = false;
    private boolean isSessionFinished = false;
    private boolean isRequestInFlight = false;
    private boolean lastBotMessageWasError = false;
    private boolean hasConsumedTrialThisSession = false;
    private long currentSessionId = -1L;

    // Cycle Onboarding Chat State (0 = inactive, 1 = start date, 2 = period days, 3 = cycle length)
    private int cycleOnboardingStep = 0;
    private boolean hasOfferedCycleSetupThisSession = false;
    private String pendingLastPeriodDate = "";
    private int pendingPeriodDays = 5;

    // Post-session Grounding Exercise State (0 = inactive, 1 = offer, 2 = place, 3 = doing, 4 = check-in)
    private boolean hasOfferedExerciseThisSession = false;
    private int exerciseFlowStep = 0;
    private GroundingExerciseHelper.Problem activeExerciseProblem = GroundingExerciseHelper.Problem.GENERAL_GROUNDING;
    private GroundingExerciseHelper.ExercisePlan activeExercisePlan = null;

    private int durationMinutes;
    private String category;
    private boolean isProcessingMessage = false;
    private int targetSeconds;
    private int secondsElapsed = 0;
    private boolean isTimeUpPrompted = false;
    private boolean isWindDownWarned = false;
    private boolean pendingTimeUpDialog = false;
    private int wrapUpGraceTicks = 0;

    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private Runnable timerRunnable;

    private NetworkHelper.Monitor networkMonitor;
    private AlertDialog offlineAlertDialog;

    private AntaraDatabaseHelper dbHelper;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        dbHelper = new AntaraDatabaseHelper(this);
        sessionManager = new SessionManager(this);

        tvTimer = findViewById(R.id.tv_chat_timer);
        tvCategory = findViewById(R.id.tv_chat_category);
        tvOptionsLabel = findViewById(R.id.tv_options_label);
        btnFinish = findViewById(R.id.btn_chat_finish);
        btnSend = findViewById(R.id.btn_chat_send);
        pbTimer = findViewById(R.id.pb_chat_time);
        rvChat = findViewById(R.id.rv_chat);
        etInput = findViewById(R.id.et_chat_input);
        layoutOptionsContainer = findViewById(R.id.layout_options_container);
        scrollOptions = findViewById(R.id.scroll_options);
        layoutOptions = findViewById(R.id.layout_options);

        messageList = new ArrayList<>();
        askedQuestions = new HashSet<>();
        emotionsLog = new ArrayList<>();
        previousTopics = new HashSet<>();
        turnCount = 0;

        chatAdapter = new ChatAdapter(messageList);
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        rvChat.setLayoutManager(layoutManager);
        rvChat.setAdapter(chatAdapter);

        boolean isResume = getIntent().getBooleanExtra("is_resume", false);
        DraftSessionManager.DraftSession draft = isResume ? DraftSessionManager.getDraft(this, sessionManager.getUserId()) : null;

        if (isResume && draft != null) {
            hasConsumedTrialThisSession = true;
            category = draft.category;
            durationMinutes = draft.durationMinutes;
            secondsElapsed = draft.secondsElapsed;
            currentSessionId = draft.sessionId;
            targetSeconds = durationMinutes * 60;
            messageList.addAll(draft.messages);
            turnCount = countUserMessages();

            cancelInactivityAlarm();
            isResumingInterruptionCheckIn = true;

            messageList.add(new ChatMessage(
                    "Welcome back. I noticed you stepped away earlier. Was everything okay, or did the conversation start to feel a little heavy?",
                    false
            ));
            chatAdapter.notifyDataSetChanged();
            rvChat.scrollToPosition(chatAdapter.getLastAdapterPosition());

            displayOptionButtons(Arrays.asList(
                    "I got interrupted",
                    "It felt a bit overwhelming",
                    "I lost my train of thought",
                    "I just needed a breather",
                    "I'm ready to continue"
            ));
        } else {
            durationMinutes = getIntent().getIntExtra("duration_minutes", 5);
            category = getIntent().getStringExtra("category");
            if (category == null) category = "daily_routine";
            targetSeconds = durationMinutes * 60;

            AntaraDatabaseHelper.UserProfile initProfile = dbHelper.getUserProfile(sessionManager.getUserId());
            if (!SubscriptionHelper.canStartReflection(initProfile)) {
                Intent subIntent = new Intent(ChatActivity.this, SubscriptionActivity.class);
                subIntent.putExtra(SubscriptionActivity.EXTRA_FROM_LIMIT_GATE, true);
                subIntent.putExtra(SubscriptionActivity.EXTRA_LAUNCH_CHAT_AFTER, true);
                subIntent.putExtra(SubscriptionActivity.EXTRA_CHAT_DURATION, durationMinutes);
                subIntent.putExtra(SubscriptionActivity.EXTRA_CHAT_CATEGORY, category);
                startActivity(subIntent);
                finish();
                return;
            }
            String personaKey = (initProfile != null && PersonaHelper.isValidKey(initProfile.companionPersona))
                    ? initProfile.companionPersona
                    : sessionManager.getCompanionPersona();
            PersonaHelper.Persona activePersona = PersonaHelper.getOrDefault(personaKey);
            messageList.add(new ChatMessage(activePersona.greeting, false));

            boolean alreadyTracking = initProfile != null && (initProfile.cycleTracking || !initProfile.lastPeriodDate.isEmpty());
            if ("cycle_mood".equals(category) && !alreadyTracking) {
                hasOfferedCycleSetupThisSession = true;
                cycleOnboardingStep = 1;
                messageList.add(new ChatMessage(
                        "Emotions often shift across different days of a cycle. To personalize my support, when did your last period start?",
                        false
                ));
                chatAdapter.notifyDataSetChanged();
                displayOptionButtons(Arrays.asList("Today", "Yesterday", "2 days ago", "Pick exact date", "Skip for now"));
            } else {
                QuestionBank.QuestionItem firstQ = QuestionBank.getNextQuestion(category, askedQuestions);
                messageList.add(new ChatMessage(firstQ.text, false));
                chatAdapter.notifyDataSetChanged();

                displayOptionButtons(firstQ.options);
            }
        }

        if (tvCategory != null) {
            tvCategory.setText(formatCategoryLabel(category));
        }
        if (tvTimer != null) {
            tvTimer.setOnClickListener(v -> {
                if (!isSessionFinished && !inSafetyHoldMode) {
                    showContinuationDialog("Would you like to extend your session duration or wrap up your reflection?");
                }
            });
        }
        updateTimerUI();

        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String typedText = etInput.getText().toString().trim();
                if (!typedText.isEmpty()) {
                    etInput.setText("");
                    processUserMessage(typedText);
                }
            }
        });

        btnFinish.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestEndSession();
            }
        });

        startTimer();
        setupNetworkMonitor();
    }

    private void setupNetworkMonitor() {
        networkMonitor = new NetworkHelper.Monitor(this, new NetworkHelper.Listener() {
            @Override
            public void onConnectionLost() {
                if (isFinishing() || isDestroyed() || isSessionFinished) return;
                showOfflinePrompt(
                        "Connection lost in between. Please check your internet connection so we can continue your conversation.",
                        lastBotMessageWasError
                );
            }

            @Override
            public void onConnectionRestored() {
                if (isFinishing() || isDestroyed() || isSessionFinished) return;
                if (offlineAlertDialog != null && offlineAlertDialog.isShowing()) {
                    offlineAlertDialog.dismiss();
                }
                Toast.makeText(
                        ChatActivity.this,
                        lastBotMessageWasError ? "Back online. Tap Retry to continue." : "Internet connection restored.",
                        Toast.LENGTH_SHORT
                ).show();
            }
        });
    }

    private void showOfflinePrompt(String message, boolean withRetry) {
        if (isFinishing() || isDestroyed() || isSessionFinished) return;
        if (offlineAlertDialog != null && offlineAlertDialog.isShowing()) return;
        offlineAlertDialog = NetworkHelper.showCheckInternetDialog(
                this,
                message,
                withRetry ? this::requestLlmReply : null
        );
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (networkMonitor != null) {
            networkMonitor.start();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (networkMonitor != null) {
            networkMonitor.stop();
        }
    }

    private String formatCategoryLabel(String cat) {
        if (cat == null) return "Daily routine";
        switch (cat) {
            case "stress":
                return "Stress & overwhelm";
            case "sadness":
                return "Low energy";
            case "cycle_mood":
                return "Cycle & hormonal mood";
            case "relationships":
                return "Relationships";
            case "general":
                return "General reflection";
            case "daily_routine":
            default:
                return "Daily routine";
        }
    }

    private void displayOptionButtons(List<String> options) {
        layoutOptions.removeAllViews();
        if (options == null || options.isEmpty()) {
            layoutOptionsContainer.setVisibility(View.GONE);
            return;
        }

        layoutOptionsContainer.setVisibility(View.VISIBLE);
        if (tvOptionsLabel != null) {
            tvOptionsLabel.setText(turnCount == 0 ? "A place to start" : "Suggested replies");
        }

        int padH = dpToPx(16);
        int padV = dpToPx(10);
        int marginEnd = dpToPx(8);

        for (int idx = 0; idx < options.size(); idx++) {
            final String option = options.get(idx);
            TextView btn = new TextView(this);
            btn.setText(option);
            btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            btn.setTypeface(ResourcesCompat.getFont(this, R.font.nunito_semibold));
            btn.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            btn.setBackgroundResource(R.drawable.bg_option_button);
            btn.setGravity(Gravity.CENTER);
            btn.setPadding(padH, padV, padH, padV);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            params.setMargins(0, dpToPx(2), marginEnd, dpToPx(2));
            btn.setLayoutParams(params);

            btn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    handleOptionClick(option);
                }
            });

            btn.setAlpha(0f);
            btn.setTranslationY(14f);
            layoutOptions.addView(btn);
            btn.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(idx * 45L)
                    .setDuration(220)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
        }

        scrollOptions.post(new Runnable() {
            @Override
            public void run() {
                scrollOptions.fullScroll(HorizontalScrollView.FOCUS_LEFT);
            }
        });
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }

    private void handleOptionClick(String option) {
        if (isProcessingMessage) return;
        isProcessingMessage = true;

        layoutOptions.removeAllViews();
        layoutOptionsContainer.setVisibility(View.GONE);

        String lower = option.toLowerCase(Locale.ROOT).trim();

        if ("add emergency contact".equals(lower)) {
            isProcessingMessage = false;
            showAddEmergencyContactDialog();
            return;
        }

        if (lower.startsWith("send check-in")) {
            long userId = sessionManager.getUserId();
            AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);
            if (profile != null && profile.trustedContactPhone != null && !profile.trustedContactPhone.trim().isEmpty()) {
                String contactName = profile.trustedContactName.isEmpty() ? "Trusted Contact" : profile.trustedContactName;
                String userName = profile.fullName.isEmpty() ? "Your friend" : profile.fullName;
                String smsText = "Hello " + contactName + ", this is a gentle note from Antara. "
                        + userName + " is going through a heavy moment today. Please reach out for a friendly check-in when you can.";
                sendSmsViaIntent(profile.trustedContactPhone.trim(), smsText);
                isProcessingMessage = false;
                return;
            }
        }

        if (lower.startsWith("call ")) {
            if (option.contains("14416")) {
                isProcessingMessage = false;
                dialPhoneNumber("14416");
                return;
            } else if (option.contains("1800-599-0019") || lower.contains("kiran")) {
                isProcessingMessage = false;
                dialPhoneNumber("18005990019");
                return;
            } else if (option.contains("9999 666 555") || lower.contains("vandrevala")) {
                isProcessingMessage = false;
                dialPhoneNumber("9999666555");
                return;
            }
            long userId = sessionManager.getUserId();
            AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);
            if (profile != null && profile.trustedContactPhone != null && !profile.trustedContactPhone.trim().isEmpty()) {
                isProcessingMessage = false;
                dialPhoneNumber(profile.trustedContactPhone.trim());
                return;
            }
        }

        if (lower.contains("extend session (+5")) {
            isProcessingMessage = false;
            extendSessionDuration(5, false);
            return;
        }

        if (lower.contains("extend time (custom)") || lower.contains("extend by custom")) {
            isProcessingMessage = false;
            showCustomExtendDialog();
            return;
        }

        if (lower.equals("i'm ready to wrap up") || lower.contains("wrap up & view summary")) {
            isProcessingMessage = false;
            requestEndSession();
            return;
        }

        if (lower.contains("ready to finish")
                || lower.contains("finish session")
                || lower.contains("finish reflection")
                || lower.contains("not right now, finish")) {
            isProcessingMessage = false;
            finishSession();
            return;
        }

        if (exerciseFlowStep == 3 && lower.contains("guided breathing")) {
            isProcessingMessage = false;
            GroundingExerciseHelper.showGuidedBreathingPacer(this, activeExercisePlan, this::askPostExerciseCheckIn);
            return;
        }

        processUserMessage(option);
        isProcessingMessage = false;
    }

    private void sendSmsViaIntent(String phone, String text) {
        Intent intent = new Intent(Intent.ACTION_SENDTO);
        intent.setData(Uri.parse("smsto:" + Uri.encode(phone)));
        intent.putExtra("sms_body", text);
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Could not open messaging app", Toast.LENGTH_SHORT).show();
        }
    }

    private void dialPhoneNumber(String phone) {
        Intent intent = new Intent(Intent.ACTION_DIAL);
        intent.setData(Uri.parse("tel:" + phone));
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Could not open phone dialer", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean hasSavedEmergencyContact() {
        long userId = sessionManager.getUserId();
        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);
        return profile != null && profile.trustedContactPhone != null && !profile.trustedContactPhone.trim().isEmpty();
    }

    private void processUserMessage(String userText) {
        if (userText == null || userText.trim().isEmpty()) return;

        if ("add emergency contact".equalsIgnoreCase(userText.trim())) {
            showAddEmergencyContactDialog();
            return;
        }

        if ("Retry".equalsIgnoreCase(userText.trim())) {
            requestLlmReply();
            return;
        }

        clearTransientErrorBubble();

        if (cycleOnboardingStep == 1 && "pick exact date".equalsIgnoreCase(userText.trim())) {
            openCycleDatePickerInChat();
            return;
        }

        // 1. Add User Message & consume 1 free trial on first user turn of a new session
        messageList.add(new ChatMessage(userText, true));
        chatAdapter.notifyLastMessageInserted();
        rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
        if (!hasConsumedTrialThisSession) {
            hasConsumedTrialThisSession = true;
            long uid = sessionManager.getUserId();
            AntaraDatabaseHelper.UserProfile p = dbHelper.getUserProfile(uid);
            if (p != null && !SubscriptionHelper.hasActivePaidPlan(p)) {
                dbHelper.incrementFreeTrialsUsed(uid);
            }
        }

        if ("i'd like to track my cycle".equalsIgnoreCase(userText.trim())
                || "track my cycle".equalsIgnoreCase(userText.trim())
                || "set up cycle tracking".equalsIgnoreCase(userText.trim())) {
            startCycleOnboarding();
            return;
        }

        if (cycleOnboardingStep > 0) {
            handleCycleOnboardingReply(userText);
            return;
        }

        if (exerciseFlowStep > 0) {
            handleExerciseFlowReply(userText);
            return;
        }

        // 2. If already in Safe Space Hold Mode, handle de-escalation
        if (inSafetyHoldMode) {
            handleSafetySupportModeUserReply(userText);
            return;
        }

        // Check if user requested to talk to a real person / human helpline
        String lower = userText.toLowerCase(Locale.ROOT);
        if (lower.contains("talk to a real person") || lower.contains("real person")
                || lower.contains("talk to a human") || lower.contains("speak to a human")
                || lower.contains("counselor") || lower.contains("therapist")
                || lower.contains("talk to someone real") || lower.contains("call someone")
                || lower.contains("real counselor") || lower.contains("human support")
                || lower.contains("speak to someone")) {
            handleTalkToRealPersonRequest();
            return;
        }

        // 3. On-Device NLP Crisis & Extreme Emotion Check
        if (CrisisClassifier.checkCrisis(userText)) {
            triggerSafetySupportMode();
            return;
        }

        // 4. Interruption / Resumption Check-in Handler
        if (isResumingInterruptionCheckIn) {
            handleResumeCheckInReply(userText);
            return;
        }

        // 5. On-Device NLP Emotion Analysis
        NLPEmotionAnalyzer.EmotionResult analysis = NLPEmotionAnalyzer.analyze(userText);
        emotionsLog.add(analysis.primaryEmotion);

        // Offer cycle tracking gently once if user mentions periods/PMS and has not set it up yet
        if (!hasOfferedCycleSetupThisSession && CycleTrackerHelper.mentionsCycle(userText)) {
            AntaraDatabaseHelper.UserProfile prof = dbHelper.getUserProfile(sessionManager.getUserId());
            if (prof == null || (!prof.cycleTracking && prof.lastPeriodDate.isEmpty())) {
                hasOfferedCycleSetupThisSession = true;
                startCycleOnboarding();
                return;
            }
        }

        // 6. Generate real, context-aware LLM response (PII-scrubbed, no random fallback)
        turnCount++;
        requestLlmReply();
    }

    private void clearTransientErrorBubble() {
        if (lastBotMessageWasError && !messageList.isEmpty()) {
            int lastIdx = messageList.size() - 1;
            if (!messageList.get(lastIdx).isUser()) {
                messageList.remove(lastIdx);
                chatAdapter.notifyDataSetChanged();
            }
            lastBotMessageWasError = false;
        }
    }

    private void requestLlmReply() {
        if (isRequestInFlight) return;
        clearTransientErrorBubble();

        if (!NetworkHelper.isOnline(this)) {
            lastBotMessageWasError = true;
            btnSend.setEnabled(true);
            btnSend.setAlpha(1.0f);
            chatAdapter.setTyping(false);
            messageList.add(new ChatMessage("Connection lost. Please check your internet connection and tap Retry.", false));
            chatAdapter.notifyLastMessageInserted();
            rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
            displayOptionButtons(java.util.Collections.singletonList("Retry"));
            showOfflinePrompt("Your internet connection appears to be off. Please check your internet connection and try again.", true);
            return;
        }

        isRequestInFlight = true;

        long userId = sessionManager.getUserId();
        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);
        String cycleContext = CycleTrackerHelper.buildPromptContext(profile);
        String contactName = (profile != null) ? profile.trustedContactName : "";
        String userName = sessionManager.getUserName();

        btnSend.setEnabled(false);
        btnSend.setAlpha(0.6f);
        layoutOptionsContainer.setVisibility(View.GONE);
        chatAdapter.setTyping(true);
        rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());

        int remainingSeconds = targetSeconds > 0 ? Math.max(0, targetSeconds - secondsElapsed) : -1;
        String personaKey = (profile != null && PersonaHelper.isValidKey(profile.companionPersona))
                ? profile.companionPersona
                : sessionManager.getCompanionPersona();

        LlmChatService.generateReplyAsync(
                this,
                messageList,
                category,
                cycleContext,
                userName,
                contactName,
                remainingSeconds,
                personaKey,
                new LlmChatService.Callback() {
                    @Override
                    public void onSuccess(LlmChatService.LlmReply reply) {
                        isRequestInFlight = false;
                        if (isFinishing() || isSessionFinished) return;
                        btnSend.setEnabled(true);
                        btnSend.setAlpha(1.0f);
                        chatAdapter.setTyping(false);
                        lastBotMessageWasError = false;

                        messageList.add(new ChatMessage(reply.replyText, false));
                        chatAdapter.notifyLastMessageInserted();
                        rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());

                        displayOptionButtons(reply.quickOptions);
                        if (pendingTimeUpDialog) {
                            wrapUpGraceTicks = 3;
                        }
                    }

                    @Override
                    public void onError(String errorMessage) {
                        isRequestInFlight = false;
                        if (isFinishing() || isSessionFinished) return;
                        btnSend.setEnabled(true);
                        btnSend.setAlpha(1.0f);
                        chatAdapter.setTyping(false);
                        lastBotMessageWasError = true;

                        messageList.add(new ChatMessage(errorMessage, false));
                        chatAdapter.notifyLastMessageInserted();
                        rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());

                        displayOptionButtons(java.util.Collections.singletonList("Retry"));
                        if (!NetworkHelper.isOnline(ChatActivity.this)
                                || (errorMessage != null && (errorMessage.contains("internet") || errorMessage.contains("Connection lost")))) {
                            showOfflinePrompt("Connection was lost before Antara could reply. Please check your internet connection and tap Retry.", true);
                        }
                        if (pendingTimeUpDialog) {
                            wrapUpGraceTicks = 3;
                        }
                    }
                }
        );
    }

    private void handleResumeCheckInReply(String userText) {
        isResumingInterruptionCheckIn = false;
        String lower = userText.toLowerCase(Locale.ROOT);

        String acknowledgement;
        if (lower.contains("overwhelm") || lower.contains("heavy") || lower.contains("too much") || lower.contains("stress") || lower.contains("hard")) {
            acknowledgement = "Thank you for being honest. Stepping away when things feel heavy is a kind way to look after yourself. There's no pressure here—we can take things slowly.";
        } else if (lower.contains("interrupt") || lower.contains("busy") || lower.contains("call") || lower.contains("work") || lower.contains("distract")) {
            acknowledgement = "Interruptions happen all the time. I'm glad you could take a quiet moment to come back.";
        } else if (lower.contains("breather") || lower.contains("break") || lower.contains("pause") || lower.contains("rest") || lower.contains("train of thought")) {
            acknowledgement = "Taking a breather is always welcome here. You're in control of the pace.";
        } else {
            acknowledgement = "Thank you for letting me know. I'm here whenever you're ready, with no rush.";
        }

        QuestionBank.QuestionItem nextQ = QuestionBank.getNextQuestion(category, askedQuestions);
        messageList.add(new ChatMessage(acknowledgement, false));
        messageList.add(new ChatMessage(nextQ.text, false));
        chatAdapter.notifyMessagesAppended(2);
        rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());

        displayOptionButtons(nextQ.options);
    }

    // --- Safety Support Mode & Emergency Contact Flow ---

    private void triggerSafetySupportMode() {
        inSafetyHoldMode = true;
        safetySupportStep = 1;

        long userId = sessionManager.getUserId();
        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);

        boolean hasContact = (profile != null
                && profile.trustedContactPhone != null
                && !profile.trustedContactPhone.trim().isEmpty());

        if (hasContact) {
            String crisisMsg = CrisisClassifier.buildCrisisMessageWithContact(
                    profile.trustedContactName,
                    profile.trustedContactPhone,
                    profile.trustedContactEmail);
            messageList.add(new ChatMessage(crisisMsg, false, "crisis", true));
            dispatchEmergencyContactAlert();
        } else {
            String crisisMsg = CrisisClassifier.buildCrisisMessageWithoutContact();
            messageList.add(new ChatMessage(crisisMsg, false, "crisis", true));
        }

        messageList.add(new ChatMessage(
                "I'm staying right here with you. Take all the time you need—there is no rush.\n\n"
                        + "How are you feeling in this moment? Are you somewhere safe right now?",
                false
        ));

        chatAdapter.notifyDataSetChanged();
        rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());

        List<String> options = new ArrayList<>();
        if (!hasContact) {
            options.add("Add emergency contact");
            options.add("Call Tele-MANAS (14416)");
            options.add("I'm reaching out to someone I trust");
        } else {
            String callBtn = "Call " + (profile.trustedContactName.isEmpty() ? "contact" : profile.trustedContactName);
            options.add(callBtn);
            options.add("Send check-in SMS");
            options.add("Call Tele-MANAS (14416)");
        }
        options.add("I'm in a safe space");
        options.add("Can we do a breathing exercise?");
        options.add("Still feeling overwhelmed");
        options.add("Feeling a little calmer now");

        displayOptionButtons(options);
    }

    private void showAddEmergencyContactDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add emergency contact");
        builder.setMessage("Add someone you trust so you can reach out to them quickly during heavy moments.");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(20);
        layout.setPadding(pad, pad / 2, pad, pad / 2);

        final EditText etName = new EditText(this);
        etName.setHint("Name (e.g. Mom, Best friend)");
        etName.setBackgroundResource(R.drawable.bg_input);
        etName.setPadding(dpToPx(14), dpToPx(12), dpToPx(14), dpToPx(12));
        etName.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        layout.addView(etName);

        final EditText etPhone = new EditText(this);
        etPhone.setHint("Phone number");
        etPhone.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
        etPhone.setBackgroundResource(R.drawable.bg_input);
        etPhone.setPadding(dpToPx(14), dpToPx(12), dpToPx(14), dpToPx(12));
        etPhone.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dpToPx(12);
        etPhone.setLayoutParams(lp);
        layout.addView(etPhone);

        final EditText etEmail = new EditText(this);
        etEmail.setHint("Email address (optional)");
        etEmail.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        etEmail.setBackgroundResource(R.drawable.bg_input);
        etEmail.setPadding(dpToPx(14), dpToPx(12), dpToPx(14), dpToPx(12));
        etEmail.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        LinearLayout.LayoutParams lpEmail = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lpEmail.topMargin = dpToPx(12);
        etEmail.setLayoutParams(lpEmail);
        layout.addView(etEmail);

        builder.setView(layout);

        builder.setPositiveButton("Save contact", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String name = etName.getText().toString().trim();
                String phone = etPhone.getText().toString().trim();
                String email = etEmail.getText().toString().trim();
                if (phone.isEmpty()) {
                    Toast.makeText(ChatActivity.this, "Please enter a phone number", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (name.isEmpty()) name = "Trusted Contact";
                final String finalName = name;
                AntaraDatabaseHelper.UserProfile curProfile = dbHelper.getUserProfile(sessionManager.getUserId());
                EmergencyContactHelper.verifyUserEmailBeforeAction(
                        ChatActivity.this,
                        curProfile != null ? curProfile.email : sessionManager.getUserEmail(),
                        "adding an emergency contact",
                        new Runnable() {
                            @Override
                            public void run() {
                                saveEmergencyContactAndNotify(finalName, phone, email);
                            }
                        }
                );
            }
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void saveEmergencyContactAndNotify(String name, String phone, String email) {
        long userId = sessionManager.getUserId();
        dbHelper.updateEmergencyContact(userId, name, phone, email);
        dbHelper.setVerification(userId, AntaraDatabaseHelper.COL_USER_CONTACT_VERIFIED, true);
        CloudSyncManager.syncUserNowAsync(this, userId, null);

        EmergencyContactHelper.notifyEmergencyContact(
                this,
                sessionManager.getUserName(),
                name,
                phone,
                email
        );

        StringBuilder sb = new StringBuilder();
        sb.append("Emergency contact saved on this device:\n");
        sb.append("• Name: ").append(name).append("\n");
        sb.append("• Phone: ").append(phone).append("\n");
        if (email != null && !email.trim().isEmpty()) {
            sb.append("• Email: ").append(email.trim()).append("\n");
        }
        sb.append("\nYou can call or open a check-in text for them below.");

        messageList.add(new ChatMessage(sb.toString(), false));
        chatAdapter.notifyLastMessageInserted();
        rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());

        dispatchEmergencyContactAlert();

        displayOptionButtons(Arrays.asList(
                "Call " + name,
                "Send check-in SMS",
                "Call Tele-MANAS (14416)",
                "I'm in a safe space",
                "Can we do a breathing exercise?",
                "Feeling a little calmer now"
        ));
    }

    private void dispatchEmergencyContactAlert() {
        long userId = sessionManager.getUserId();
        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);

        if (profile != null && profile.trustedContactPhone != null && !profile.trustedContactPhone.trim().isEmpty()) {
            String contactName = profile.trustedContactName.isEmpty() ? "Trusted Contact" : profile.trustedContactName;
            messageList.add(new ChatMessage(
                    "A check-in message is ready for " + contactName + ". Tap 'Send check-in SMS' below to open your messaging app with it.",
                    false
            ));
        }
    }

    private void handleSafetySupportModeUserReply(String userText) {
        String lower = userText.toLowerCase(Locale.ROOT);

        if (lower.contains("add emergency contact") || lower.contains("add contact") || lower.contains("set contact")) {
            showAddEmergencyContactDialog();
            return;
        }

        Pattern phonePat = Pattern.compile("(\\+?\\d{1,3}[- ]?)?(\\d{10})");
        Matcher m = phonePat.matcher(userText);
        if (m.find() && (!hasSavedEmergencyContact() || lower.contains("contact") || lower.contains("phone") || lower.contains("mom") || lower.contains("dad") || lower.contains("friend") || lower.contains("number") || userText.length() < 30)) {
            String extractedPhone = m.group();
            String extractedName = userText.replace(extractedPhone, "").replaceAll("(?i)(my|emergency|contact|is|name|phone|number|save|add|:|trusted)", "").trim();
            if (extractedName.isEmpty()) extractedName = "Trusted Contact";
            saveEmergencyContactAndNotify(extractedName, extractedPhone, "");
            return;
        }

        if (lower.contains("reaching out") || lower.contains("someone i trust") || lower.contains("called a friend") || lower.contains("talking to family")) {
            messageList.add(new ChatMessage(
                    "I'm really glad you're reaching out to someone you trust. Connecting with a real person can help a lot right now.\n\n"
                            + "I'll stay right here. Whenever you're ready, we can take a few slow breaths together or wrap up so you can rest.",
                    false
            ));
            chatAdapter.notifyLastMessageInserted();
            rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());

            displayOptionButtons(Arrays.asList(
                    "Can we do a breathing exercise?",
                    "Feeling a little calmer now",
                    "Let's wrap up and rest today"
            ));
            return;
        }

        if (safetySupportStep == 99) {
            if (lower.contains("wrap up") || lower.contains("rest today") || lower.contains("finish")) {
                finishSession();
                return;
            } else if (lower.contains("continue") || lower.contains("ready") || lower.contains("gently")) {
                inSafetyHoldMode = false;
                safetySupportStep = 0;
                QuestionBank.QuestionItem nextQ = QuestionBank.getNextQuestion("general", askedQuestions);
                messageList.add(new ChatMessage("I'm glad we took that pause together. Whenever you're ready:", false));
                messageList.add(new ChatMessage(nextQ.text, false));
                chatAdapter.notifyMessagesAppended(2);
                rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
                displayOptionButtons(nextQ.options);
                return;
            }
        }

        boolean feelingCalmer = (lower.contains("calm") || lower.contains("better") || lower.contains("safe space") || lower.contains("okay now") || lower.contains("lighter") || lower.contains("grounded"))
                && !lower.contains("not safe") && !lower.contains("still") && !lower.contains("worse");

        boolean wantsBreathing = lower.contains("breath") || lower.contains("breathing");

        if (feelingCalmer) {
            messageList.add(new ChatMessage(
                    "I'm glad you're feeling a little steadier now. We can take things slowly from here.\n\n"
                            + "Would you like to gently continue reflecting, or wrap up and rest for today?",
                    false
            ));
            chatAdapter.notifyLastMessageInserted();
            rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());

            displayOptionButtons(Arrays.asList(
                    "Let's wrap up and rest today",
                    "I feel ready to gently continue",
                    "I want to sit quietly for a bit"
            ));

            safetySupportStep = 99;
            return;
        }

        if (wantsBreathing || safetySupportStep == 1) {
            safetySupportStep = 2;
            messageList.add(new ChatMessage(
                    "Let's slow down for a moment. You don't have to carry everything at once.\n\n"
                            + "Notice your feet resting on the floor, or place a hand gently over your chest. Breathe in slowly for 4 seconds, pause for 2, and breathe out for 4.\n\n"
                            + "How does your body feel right now?",
                    false
            ));
            chatAdapter.notifyLastMessageInserted();
            rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());

            List<String> opts = new ArrayList<>();
            opts.add("Breathing slowly with you");
            opts.add("Feeling a little calmer now");
            opts.add("Still feeling very shaky");
            if (!hasSavedEmergencyContact()) {
                opts.add("Add emergency contact");
            }
            opts.add("Can you stay with me?");
            displayOptionButtons(opts);
            return;
        }

        if (safetySupportStep == 2) {
            safetySupportStep = 3;
            messageList.add(new ChatMessage(
                    "There is no pressure to fix anything right now. Whatever heavy feelings are here, you're allowed to let them be.\n\n"
                            + "If you can, take a sip of cool water or get comfortable somewhere warm.",
                    false
            ));
            chatAdapter.notifyLastMessageInserted();
            rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());

            List<String> opts = new ArrayList<>();
            opts.add("Took a sip of water");
            opts.add("Feeling a little calmer now");
            opts.add("Still feeling very heavy");
            if (!hasSavedEmergencyContact()) {
                opts.add("Add emergency contact");
            }
            opts.add("I just needed someone to listen");
            displayOptionButtons(opts);
            return;
        }

        messageList.add(new ChatMessage(
                "I'm right here with you. You can also call Tele-MANAS toll-free at 14416 anytime to speak with a trained person who will listen without judgment.\n\n"
                        + "Take it one breath at a time. What would feel gentlest right now?",
                false
        ));
        chatAdapter.notifyLastMessageInserted();
        rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());

        List<String> fallbackOpts = new ArrayList<>();
        fallbackOpts.add("Feeling a little calmer now");
        fallbackOpts.add("I'm going to lie down and rest");
        fallbackOpts.add("Call Tele-MANAS (14416)");
        if (!hasSavedEmergencyContact()) {
            fallbackOpts.add("Add emergency contact");
        }
        fallbackOpts.add("Still feeling overwhelmed");
        displayOptionButtons(fallbackOpts);
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveDraftAndScheduleAlarm();
    }

    private void saveDraftAndScheduleAlarm() {
        if (!isSessionFinished && messageList != null && hasUserMessage()) {
            long userId = sessionManager.getUserId();
            persistOngoingSessionToHistory();
            DraftSessionManager.saveDraft(this, userId, currentSessionId, category, durationMinutes, secondsElapsed, messageList);

            AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (alarmManager != null) {
                Intent notifyIntent = new Intent(this, NotificationReceiver.class);
                PendingIntent pi = PendingIntent.getBroadcast(
                        this,
                        NotificationReceiver.NOTIFICATION_ID,
                        notifyIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0)
                );
                long triggerAt = System.currentTimeMillis() + (60 * 60 * 1000L);
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            }
        }
    }

    private boolean hasUserMessage() {
        if (messageList == null) return false;
        for (ChatMessage m : messageList) {
            if (m != null && m.isUser()) return true;
        }
        return false;
    }

    private int countUserMessages() {
        if (messageList == null) return 0;
        int count = 0;
        for (ChatMessage m : messageList) {
            if (m != null && m.isUser()) count++;
        }
        return count;
    }

    private void persistOngoingSessionToHistory() {
        if (!hasUserMessage()) return;
        long userId = sessionManager.getUserId();
        String dominant = !emotionsLog.isEmpty() ? emotionsLog.get(0) : "reflective";
        int exchangesCount = Math.max(1, countUserMessages());
        String emotionsJoined = android.text.TextUtils.join(",", emotionsLog);
        int mins = durationMinutes > 0 ? durationMinutes : Math.max(1, secondsElapsed / 60);
        String summary = "Paused mid-reflection (" + exchangesCount
                + (exchangesCount == 1 ? " reflection" : " reflections")
                + "). Tone leaned toward " + dominant.replace('_', ' ') + ".";
        currentSessionId = dbHelper.saveOrUpdateSession(
                currentSessionId, userId, mins, category, dominant, summary, exchangesCount, emotionsJoined, messageList);
    }

    @Override
    public void onBackPressed() {
        if (isSessionFinished) {
            super.onBackPressed();
            return;
        }
        if (!hasUserMessage()) {
            DraftSessionManager.clearDraft(this, sessionManager.getUserId());
            super.onBackPressed();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Leave reflection?")
                .setMessage("Your conversation will be saved in Journal history so you never lose it.")
                .setPositiveButton("Finish & view summary", (d, w) -> finishSession())
                .setNeutralButton("Pause & exit", (d, w) -> {
                    saveDraftAndScheduleAlarm();
                    finish();
                })
                .setNegativeButton("Keep chatting", null)
                .show();
    }

    private void cancelInactivityAlarm() {
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            Intent notifyIntent = new Intent(this, NotificationReceiver.class);
            PendingIntent pi = PendingIntent.getBroadcast(
                    this,
                    NotificationReceiver.NOTIFICATION_ID,
                    notifyIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0)
            );
            alarmManager.cancel(pi);
        }
    }

    private void startTimer() {
        timerRunnable = new Runnable() {
            @Override
            public void run() {
                if (isSessionFinished) return;
                secondsElapsed++;
                updateTimerUI();

                if (targetSeconds > 0 && !inSafetyHoldMode && exerciseFlowStep == 0) {
                    int remaining = Math.max(0, targetSeconds - secondsElapsed);
                    int windDownThreshold = targetSeconds >= 240 ? 60 : 30;

                    if (!isWindDownWarned && remaining > 0 && remaining <= windDownThreshold) {
                        isWindDownWarned = true;
                        showWindDownNotice(remaining);
                    }

                    boolean userHasDraft = etInput != null && !etInput.getText().toString().trim().isEmpty();
                    boolean offlineDialogShowing = offlineAlertDialog != null && offlineAlertDialog.isShowing();
                    if (secondsElapsed >= targetSeconds && !isTimeUpPrompted) {
                        if (isRequestInFlight || userHasDraft || offlineDialogShowing) {
                            pendingTimeUpDialog = true;
                            wrapUpGraceTicks = 2;
                        } else if (pendingTimeUpDialog && wrapUpGraceTicks > 0) {
                            wrapUpGraceTicks--;
                        } else {
                            pendingTimeUpDialog = false;
                            isTimeUpPrompted = true;
                            showContinuationDialog("We've gently reached your " + durationMinutes + "-minute mark. Would you like to extend your session duration or wrap up?");
                        }
                    }
                }

                timerHandler.postDelayed(this, 1000);
            }
        };
        timerHandler.postDelayed(timerRunnable, 1000);
    }

    private void showWindDownNotice(int remainingSeconds) {
        if (isFinishing() || isSessionFinished) return;
        String timeLabel = remainingSeconds >= 50 ? "about a minute left" : ("about " + remainingSeconds + " seconds left");
        String notice = "Gentle heads-up: our reflection has " + timeLabel + ". We'll start bringing your thoughts to a calm close — or you can extend the session duration anytime by tapping the timer above or choosing an option below.";

        if (!isRequestInFlight && !lastBotMessageWasError) {
            messageList.add(new ChatMessage(notice, false));
            chatAdapter.notifyLastMessageInserted();
            rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
            displayOptionButtons(Arrays.asList("Extend session (+5 min)", "Extend time (custom)", "I'm ready to wrap up"));
        } else {
            Toast.makeText(this, "Session ending soon (" + timeLabel + "). Tap timer to extend.", Toast.LENGTH_LONG).show();
        }
    }

    private void updateTimerUI() {
        if (targetSeconds == 0) {
            int m = secondsElapsed / 60;
            int s = secondsElapsed % 60;
            tvTimer.setText(String.format(Locale.getDefault(), "%02d:%02d · Open", m, s));
            pbTimer.setProgress(0);
        } else {
            int remaining = Math.max(0, targetSeconds - secondsElapsed);
            if (remaining == 0 && (pendingTimeUpDialog || isRequestInFlight)) {
                tvTimer.setText("Wrapping up...");
            } else {
                int m = remaining / 60;
                int s = remaining % 60;
                tvTimer.setText(String.format(Locale.getDefault(), "%d:%02d left", m, s));
            }
            int percent = (int) (((float) secondsElapsed / targetSeconds) * 100);
            pbTimer.setProgress(Math.min(100, percent));
        }
    }

    private void handleTalkToRealPersonRequest() {
        long userId = sessionManager.getUserId();
        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);
        boolean hasContact = profile != null && profile.trustedContactPhone != null && !profile.trustedContactPhone.trim().isEmpty();

        StringBuilder msg = new StringBuilder();
        msg.append("I completely understand. Speaking with a real person can make a big difference.\n\n");

        List<String> options = new ArrayList<>();
        if (hasContact) {
            String contactName = profile.trustedContactName.isEmpty() ? "Emergency Contact" : profile.trustedContactName;
            msg.append("Your emergency contact (recommended first):\n");
            msg.append("• ").append(contactName).append(": ").append(profile.trustedContactPhone.trim()).append("\n\n");
            options.add("Call " + contactName);
            options.add("Send check-in SMS");
        } else {
            msg.append("Calling someone you trust is often the best first step. You haven't added an emergency contact yet—you can add one right here in Antara.\n\n");
            options.add("Add emergency contact");
        }

        msg.append("Free 24/7 helplines in India:\n");
        msg.append("• Tele-MANAS (Govt. of India): 14416 / 1800-891-4416\n");
        msg.append("• Vandrevala Foundation: +91 9999 666 555");

        messageList.add(new ChatMessage(msg.toString(), false));
        chatAdapter.notifyLastMessageInserted();
        rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());

        options.add("Call Tele-MANAS (14416)");
        options.add("Call Vandrevala (+91 9999 666 555)");
        options.add("I'd like to continue reflecting here");
        displayOptionButtons(options);
    }

    private void showContinuationDialog(String message) {
        if (isFinishing() || isDestroyed()) return;

        ScrollView scroll = new ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(20);
        container.setPadding(pad, dpToPx(12), pad, dpToPx(16));
        scroll.addView(container);

        TextView tvMsg = new TextView(this);
        tvMsg.setText(message);
        tvMsg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvMsg.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        tvMsg.setPadding(0, 0, 0, dpToPx(14));
        container.addView(tvMsg);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Time check-in")
                .setView(scroll)
                .setCancelable(true)
                .create();

        dialog.setOnCancelListener(d -> {
            targetSeconds = 0;
            isTimeUpPrompted = false;
            isWindDownWarned = false;
            pendingTimeUpDialog = false;
            updateTimerUI();
            Toast.makeText(ChatActivity.this, "Switched to open reflection.", Toast.LENGTH_SHORT).show();
        });

        String[] labels = new String[]{
                "+2 minutes (brief pause)",
                "+5 minutes (gentle reflection)",
                "+10 minutes (unhurried space)",
                "Extend by custom minutes...",
                "Continue with no timer",
                "Wrap up & view summary"
        };

        for (int i = 0; i < labels.length; i++) {
            final int choice = i;
            Button btn = new Button(this);
            btn.setText(labels[i]);
            btn.setAllCaps(false);
            btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            btn.setBackgroundResource(i == 5 ? R.drawable.bg_option_selected : R.drawable.bg_option_button);
            btn.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dpToPx(8);
            btn.setLayoutParams(lp);
            btn.setPadding(dpToPx(14), dpToPx(10), dpToPx(14), dpToPx(10));

            btn.setOnClickListener(v -> {
                dialog.dismiss();
                switch (choice) {
                    case 0:
                        extendSessionDuration(2, true);
                        break;
                    case 1:
                        extendSessionDuration(5, true);
                        break;
                    case 2:
                        extendSessionDuration(10, true);
                        break;
                    case 3:
                        showCustomExtendDialog();
                        break;
                    case 4:
                        targetSeconds = 0;
                        isTimeUpPrompted = false;
                        isWindDownWarned = false;
                        pendingTimeUpDialog = false;
                        updateTimerUI();
                        Toast.makeText(ChatActivity.this, "Switched to open reflection.", Toast.LENGTH_SHORT).show();
                        break;
                    case 5:
                        requestEndSession();
                        break;
                }
            });
            container.addView(btn);
        }

        dialog.show();
    }

    private void extendSessionDuration(int extraMinutes, boolean silentChat) {
        if (extraMinutes <= 0) return;
        if (targetSeconds == 0) {
            targetSeconds = secondsElapsed + (extraMinutes * 60);
            durationMinutes = Math.max(1, (int) Math.ceil(targetSeconds / 60.0));
        } else {
            targetSeconds = Math.max(targetSeconds, secondsElapsed) + (extraMinutes * 60);
            durationMinutes += extraMinutes;
        }
        isTimeUpPrompted = false;
        isWindDownWarned = false;
        pendingTimeUpDialog = false;
        wrapUpGraceTicks = 0;
        updateTimerUI();
        Toast.makeText(this, "Extended by " + extraMinutes + (extraMinutes == 1 ? " minute." : " minutes.") + " Take your time.", Toast.LENGTH_SHORT).show();

        if (!silentChat && !isRequestInFlight) {
            messageList.add(new ChatMessage("I've added " + extraMinutes + " more minutes for you. What feels most helpful to stay with right now?", false));
            chatAdapter.notifyLastMessageInserted();
            rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
            displayOptionButtons(Arrays.asList("Continue where we left off", "Something new came up", "I'm ready to wrap up"));
        }
    }

    private void showCustomExtendDialog() {
        if (isFinishing() || isDestroyed()) return;
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(20);
        container.setPadding(pad, dpToPx(12), pad, dpToPx(8));

        final EditText etMinutes = new EditText(this);
        etMinutes.setInputType(InputType.TYPE_CLASS_NUMBER);
        etMinutes.setHint("Extra minutes (1 - 120)");
        etMinutes.setText("5");
        etMinutes.setSelection(etMinutes.getText().length());
        container.addView(etMinutes);

        new AlertDialog.Builder(this)
                .setTitle("Extend session")
                .setMessage("How many extra minutes would you like to add?")
                .setView(container)
                .setPositiveButton("Extend", (d, which) -> {
                    String raw = etMinutes.getText().toString().trim();
                    try {
                        int mins = Integer.parseInt(raw);
                        if (mins >= 1 && mins <= 120) {
                            extendSessionDuration(mins, false);
                        } else {
                            Toast.makeText(ChatActivity.this, "Please enter between 1 and 120 minutes.", Toast.LENGTH_SHORT).show();
                        }
                    } catch (NumberFormatException e) {
                        Toast.makeText(ChatActivity.this, "Please enter a valid number of minutes.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void startCycleOnboarding() {
        cycleOnboardingStep = 1;
        messageList.add(new ChatMessage(
                "I can keep track of your menstrual cycle so I understand when hormones, fatigue, or cramps might be weighing on you. When did your last period start?",
                false
        ));
        chatAdapter.notifyLastMessageInserted();
        rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
        displayOptionButtons(Arrays.asList("Today", "Yesterday", "2 days ago", "Pick exact date", "Skip for now"));
    }

    private void openCycleDatePickerInChat() {
        Calendar cal = Calendar.getInstance();
        DatePickerDialog dpd = new DatePickerDialog(
                this,
                ThemeHelper.getDatePickerThemeRes(this),
                (view, year, month, dayOfMonth) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(year, month, dayOfMonth);
                    String dateStr = new SimpleDateFormat(CycleTrackerHelper.DATE_PATTERN, Locale.US).format(picked.getTime());
                    pendingLastPeriodDate = dateStr;
                    messageList.add(new ChatMessage("Started on " + CycleTrackerHelper.formatPrettyDate(dateStr), true));
                    chatAdapter.notifyLastMessageInserted();
                    rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());

                    cycleOnboardingStep = 2;
                    messageList.add(new ChatMessage(
                            "Got it. About how many days does your period usually last?",
                            false
                    ));
                    chatAdapter.notifyLastMessageInserted();
                    rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
                    displayOptionButtons(Arrays.asList("3 days", "4 days", "5 days", "6 days", "7 days"));
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        dpd.getDatePicker().setMaxDate(System.currentTimeMillis());
        dpd.show();
    }

    private void handleCycleOnboardingReply(String userText) {
        String lower = userText.toLowerCase(Locale.ROOT).trim();
        if (lower.contains("skip") || lower.contains("prefer not") || lower.equals("no")) {
            cycleOnboardingStep = 0;
            messageList.add(new ChatMessage(
                    "Of course—there's never any pressure. Tell me what's weighing on you most right now.",
                    false
            ));
            chatAdapter.notifyLastMessageInserted();
            rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
            displayOptionButtons(Arrays.asList("Feeling overwhelmed", "Just tired today", "Need someone to listen"));
            return;
        }

        if (cycleOnboardingStep == 1) {
            if (lower.contains("today")) {
                pendingLastPeriodDate = CycleTrackerHelper.daysAgoDate(0);
            } else if (lower.contains("yesterday")) {
                pendingLastPeriodDate = CycleTrackerHelper.daysAgoDate(1);
            } else if (lower.contains("2 days")) {
                pendingLastPeriodDate = CycleTrackerHelper.daysAgoDate(2);
            } else {
                Integer daysNum = extractFirstInt(lower);
                if (daysNum != null && daysNum >= 0 && daysNum <= 60) {
                    pendingLastPeriodDate = CycleTrackerHelper.daysAgoDate(daysNum);
                } else {
                    messageList.add(new ChatMessage(
                            "Tap 'Pick exact date' below (or choose Today / Yesterday / type how many days ago it started).",
                            false
                    ));
                    chatAdapter.notifyLastMessageInserted();
                    rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
                    displayOptionButtons(Arrays.asList("Today", "Yesterday", "2 days ago", "Pick exact date", "Skip for now"));
                    return;
                }
            }

            cycleOnboardingStep = 2;
            messageList.add(new ChatMessage(
                    "Got it (" + CycleTrackerHelper.formatPrettyDate(pendingLastPeriodDate) + "). About how many days does your period usually last?",
                    false
            ));
            chatAdapter.notifyLastMessageInserted();
            rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
            displayOptionButtons(Arrays.asList("3 days", "4 days", "5 days", "6 days", "7 days"));
            return;
        }

        if (cycleOnboardingStep == 2) {
            Integer parsedDays = extractFirstInt(lower);
            if (parsedDays == null || parsedDays < 2 || parsedDays > 10) {
                messageList.add(new ChatMessage(
                        "Please choose or type a number of bleeding days between 2 and 10 (most people are 4–6 days).",
                        false
                ));
                chatAdapter.notifyLastMessageInserted();
                rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
                displayOptionButtons(Arrays.asList("3 days", "4 days", "5 days", "6 days", "7 days"));
                return;
            }
            pendingPeriodDays = parsedDays;
            cycleOnboardingStep = 3;
            messageList.add(new ChatMessage(
                    "Thank you. Roughly how many days is your full cycle (from one period start date to the next)?",
                    false
            ));
            chatAdapter.notifyLastMessageInserted();
            rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
            displayOptionButtons(Arrays.asList("26 days", "28 days (average)", "30 days", "32 days", "Not sure (use 28)"));
            return;
        }

        if (cycleOnboardingStep == 3) {
            int cycleLen = 28;
            if (!lower.contains("not sure")) {
                Integer parsedLen = extractFirstInt(lower);
                if (parsedLen != null && parsedLen >= 21 && parsedLen <= 45) {
                    cycleLen = parsedLen;
                }
            }
            long userId = sessionManager.getUserId();
            AntaraDatabaseHelper.UserProfile temp = new AntaraDatabaseHelper.UserProfile(
                    userId, "", "", "", "", "", "", "not_tracking", 0,
                    true, pendingLastPeriodDate, pendingPeriodDays, cycleLen);
            CycleTrackerHelper.CycleInfo info = CycleTrackerHelper.computeCycleInfo(temp);
            dbHelper.updateCycleSettings(userId, true, pendingLastPeriodDate, pendingPeriodDays, cycleLen, info.phaseKey);
            CloudSyncManager.syncUserNowAsync(this, userId, null);

            cycleOnboardingStep = 0;
            messageList.add(new ChatMessage(
                    "Saved! You're on Day " + info.cycleDay + " of your " + cycleLen + "-day cycle ("
                            + info.phaseDisplay + "). I'll stay mindful of how your cycle may affect your energy and emotions.\n\nHow are you feeling physically and emotionally right now?",
                    false
            ));
            chatAdapter.notifyLastMessageInserted();
            rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
            displayOptionButtons(Arrays.asList("Crampy & tired", "Extra emotional today", "Irritable or tense", "Just need gentle company"));
        }
    }

    private Integer extractFirstInt(String s) {
        Matcher m = Pattern.compile("(\\d+)").matcher(s);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (Exception ignored) {}
        }
        return null;
    }

    private void requestEndSession() {
        if (isSessionFinished || !hasUserMessage() || hasOfferedExerciseThisSession) {
            finishSession();
            return;
        }
        hasOfferedExerciseThisSession = true;
        offerPostSessionExercise();
    }

    private void offerPostSessionExercise() {
        long userId = sessionManager.getUserId();
        AntaraDatabaseHelper.UserProfile profile = dbHelper.getUserProfile(userId);
        CycleTrackerHelper.CycleInfo cycleInfo = CycleTrackerHelper.computeCycleInfo(profile);
        String dominant = !emotionsLog.isEmpty() ? emotionsLog.get(emotionsLog.size() - 1) : "reflective";

        activeExerciseProblem = GroundingExerciseHelper.detectProblem(category, dominant, cycleInfo.phaseKey);
        exerciseFlowStep = 1;

        messageList.add(new ChatMessage(GroundingExerciseHelper.describeProblemOffer(activeExerciseProblem), false));
        chatAdapter.notifyLastMessageInserted();
        rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
        displayOptionButtons(Arrays.asList("Yes, I'm ready for an exercise", "Not right now, finish session"));
    }

    private void handleExerciseFlowReply(String userText) {
        String lower = userText.toLowerCase(Locale.ROOT).trim();

        if (exerciseFlowStep == 1) {
            if (lower.contains("no") || lower.contains("skip") || lower.contains("finish") || lower.contains("later")) {
                exerciseFlowStep = 0;
                finishSession();
                return;
            }
            exerciseFlowStep = 2;
            messageList.add(new ChatMessage(
                    "Where are you right now so I can match the exercise to your surroundings?",
                    false
            ));
            chatAdapter.notifyLastMessageInserted();
            rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
            displayOptionButtons(Arrays.asList(
                    "At home / private room",
                    "At work or college",
                    "In public or commuting",
                    "Lying in bed"
            ));
            return;
        }

        if (exerciseFlowStep == 2) {
            GroundingExerciseHelper.Place place = GroundingExerciseHelper.parsePlace(userText);
            activeExercisePlan = GroundingExerciseHelper.buildExercise(activeExerciseProblem, place);
            exerciseFlowStep = 3;

            messageList.add(new ChatMessage(
                    activeExercisePlan.title + "\n\n" + activeExercisePlan.instructions
                            + "\n\nTry this slowly at your own pace, or tap below for a guided breathing timer.",
                    false
            ));
            chatAdapter.notifyLastMessageInserted();
            rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
            displayOptionButtons(Arrays.asList("Start guided breathing", "I've done the exercise", "Finish session"));
            return;
        }

        if (exerciseFlowStep == 3) {
            askPostExerciseCheckIn();
            return;
        }

        if (exerciseFlowStep == 4) {
            exerciseFlowStep = 0;
            boolean feelingBetter = (lower.contains("yes") || lower.contains("better")
                    || lower.contains("calmer") || lower.contains("lighter") || lower.contains("helped"))
                    && !lower.contains("not ") && !lower.contains("still ") && !lower.contains("no");

            if (feelingBetter) {
                messageList.add(new ChatMessage(
                        "I'm really glad that gave you a little breathing room. You can keep talking if anything else is on your mind, or wrap up whenever you're ready.",
                        false
                ));
                chatAdapter.notifyLastMessageInserted();
                rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
                displayOptionButtons(Arrays.asList("Wrap up & view summary", "Keep talking a bit"));
            } else {
                // User is still not feeling better — continue empathetic Gemini conversation
                turnCount++;
                requestLlmReply();
            }
        }
    }

    private void askPostExerciseCheckIn() {
        exerciseFlowStep = 4;
        messageList.add(new ChatMessage(
                "Take a slow breath now that you finished. Are you feeling any better, calmer, or a little lighter?",
                false
        ));
        chatAdapter.notifyLastMessageInserted();
        rvChat.smoothScrollToPosition(chatAdapter.getLastAdapterPosition());
        displayOptionButtons(Arrays.asList(
                "Yes, I feel a bit better",
                "Somewhat, still a little heavy",
                "Not really, still struggling"
        ));
    }

    private void finishSession() {
        isSessionFinished = true;
        clearTransientErrorBubble();
        cancelInactivityAlarm();
        DraftSessionManager.clearDraft(this, sessionManager.getUserId());

        timerHandler.removeCallbacks(timerRunnable);

        String dominant = "calm_grounded";
        if (!emotionsLog.isEmpty()) {
            dominant = emotionsLog.get(0);
        }

        int reflectionsCount = Math.max(1, countUserMessages());
        String durationPhrase = durationMinutes > 0
                ? durationMinutes + "-minute reflection"
                : "open reflection";
        String summary = "In today's " + durationPhrase + ", you shared "
                + reflectionsCount + (reflectionsCount == 1 ? " reflection" : " reflections")
                + ". Your tone leaned toward " + dominant.replace('_', ' ')
                + ". Thank you for taking a quiet moment for yourself.";

        long userId = sessionManager.getUserId();
        String emotionsJoined = android.text.TextUtils.join(",", emotionsLog);
        currentSessionId = dbHelper.saveOrUpdateSession(
                currentSessionId, userId, durationMinutes, category, dominant, summary, reflectionsCount, emotionsJoined, messageList);
        CloudSyncManager.syncUserNowAsync(this, userId, null);

        Intent intent = new Intent(ChatActivity.this, SessionSummaryActivity.class);
        intent.putExtra("duration_minutes", durationMinutes);
        intent.putExtra("reflections_count", reflectionsCount);
        intent.putExtra("dominant_emotion", dominant);
        intent.putExtra("summary_text", summary);
        chatAdapter.setTyping(false);
        startActivity(intent);
        overridePendingTransition(R.anim.fade_in_soft, R.anim.fade_out_soft);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (networkMonitor != null) {
            networkMonitor.stop();
        }
        if (offlineAlertDialog != null && offlineAlertDialog.isShowing()) {
            offlineAlertDialog.dismiss();
        }
        if (timerHandler != null && timerRunnable != null) {
            timerHandler.removeCallbacks(timerRunnable);
        }
    }
}
