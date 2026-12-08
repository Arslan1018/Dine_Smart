package com.arslan.dinesmart.view;

import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.viewmodel.ChatbotViewModel;
import com.google.android.material.button.MaterialButton;

public class ChatbotActivity extends AppCompatActivity {

    private ImageButton btnBack;
    private RecyclerView rvChatMessages;
    private LinearLayout layoutTyping;
    private EditText etMessage;
    private MaterialButton btnSend;

    private ChatbotViewModel viewModel;
    private ChatAdapter chatAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chatbot);

        btnBack = findViewById(R.id.btnBack);
        rvChatMessages = findViewById(R.id.rvChatMessages);
        layoutTyping = findViewById(R.id.layoutTyping);
        etMessage = findViewById(R.id.etMessage);
        btnSend = findViewById(R.id.btnSend);

        btnBack.setOnClickListener(v -> finish());

        // Handle WindowInsets so typing bar sits above IME keyboard
        View rootLayout = findViewById(R.id.rootLayout);
        if (rootLayout != null) {
            ViewCompat.setOnApplyWindowInsetsListener(rootLayout, (v, insets) -> {
                int imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
                int systemBottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
                int paddingBottom = Math.max(imeBottom, systemBottom);
                v.setPadding(0, 0, 0, paddingBottom);

                if (paddingBottom > 0 && chatAdapter != null && chatAdapter.getItemCount() > 0) {
                    rvChatMessages.postDelayed(() -> rvChatMessages.smoothScrollToPosition(chatAdapter.getItemCount() - 1), 100);
                }
                return WindowInsetsCompat.CONSUMED;
            });
        }

        // Setup RecyclerView
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        rvChatMessages.setLayoutManager(layoutManager);
        chatAdapter = new ChatAdapter(this);
        rvChatMessages.setAdapter(chatAdapter);

        // Auto scroll on focus or layout change
        etMessage.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus && chatAdapter != null && chatAdapter.getItemCount() > 0) {
                rvChatMessages.postDelayed(() -> rvChatMessages.smoothScrollToPosition(chatAdapter.getItemCount() - 1), 200);
            }
        });

        rvChatMessages.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (bottom < oldBottom && chatAdapter != null && chatAdapter.getItemCount() > 0) {
                rvChatMessages.postDelayed(() -> rvChatMessages.smoothScrollToPosition(chatAdapter.getItemCount() - 1), 100);
            }
        });

        // Setup ViewModel
        viewModel = new ViewModelProvider(this).get(ChatbotViewModel.class);

        observeViewModel();

        btnSend.setOnClickListener(v -> handleSendMessage());

        etMessage.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                handleSendMessage();
                return true;
            }
            return false;
        });
    }

    private void observeViewModel() {
        viewModel.getMessagesLiveData().observe(this, messages -> {
            chatAdapter.setMessages(messages);
            if (messages != null && !messages.isEmpty()) {
                rvChatMessages.smoothScrollToPosition(messages.size() - 1);
            }
        });

        viewModel.getIsLoadingLiveData().observe(this, isLoading -> {
            if (isLoading != null && isLoading) {
                layoutTyping.setVisibility(View.VISIBLE);
                btnSend.setEnabled(false);
                btnSend.setAlpha(0.5f);
            } else {
                layoutTyping.setVisibility(View.GONE);
                btnSend.setEnabled(true);
                btnSend.setAlpha(1.0f);
            }
        });

        viewModel.getErrorToastLiveData().observe(this, errorMsg -> {
            if (errorMsg != null && !errorMsg.isEmpty()) {
                Toast.makeText(ChatbotActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
            }
        });

        viewModel.getIsLimitReachedLiveData().observe(this, isLimitReached -> {
            if (isLimitReached != null && isLimitReached) {
                etMessage.setEnabled(false);
                btnSend.setEnabled(false);
                etMessage.setHint("Session limit reached (20 messages)");
            }
        });
    }

    private void handleSendMessage() {
        String input = etMessage.getText() != null ? etMessage.getText().toString() : "";
        if (input.trim().isEmpty()) return;

        viewModel.sendMessage(input);
        etMessage.setText("");
    }
}