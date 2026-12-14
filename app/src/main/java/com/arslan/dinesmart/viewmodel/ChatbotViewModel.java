package com.arslan.dinesmart.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.arslan.dinesmart.model.ChatMessage;
import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.repository.ChatbotRepository;

import java.util.ArrayList;
import java.util.List;

public class ChatbotViewModel extends AndroidViewModel {

    private static final int MAX_MESSAGES_PER_SESSION = 20;
    private static final long DEBOUNCE_INTERVAL_MS = 1500;

    private final ChatbotRepository repository;

    private final MutableLiveData<List<ChatMessage>> messagesLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> isLoadingLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorToastLiveData = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isLimitReachedLiveData = new MutableLiveData<>(false);

    private final List<ChatMessage> messageList = new ArrayList<>();
    private final List<String> historyStrings = new ArrayList<>();
    private long lastSendTimestamp = 0;

    public ChatbotViewModel(@NonNull Application application) {
        super(application);
        this.repository = new ChatbotRepository();
        addBotGreeting();
    }

    public LiveData<List<ChatMessage>> getMessagesLiveData() { return messagesLiveData; }
    public LiveData<Boolean> getIsLoadingLiveData() { return isLoadingLiveData; }
    public LiveData<String> getErrorToastLiveData() { return errorToastLiveData; }
    public LiveData<Boolean> getIsLimitReachedLiveData() { return isLimitReachedLiveData; }

    private void addBotGreeting() {
        ChatMessage greeting = new ChatMessage(
                "Assalam-o-Alaikum! I am Sami, your AI Waiter at Spice Garden. How can I help you today? Ask me for dish recommendations, budget deals, or specials!",
                ChatMessage.TYPE_BOT
        );
        messageList.add(greeting);
        messagesLiveData.setValue(new ArrayList<>(messageList));
    }

    public void sendMessage(String input) {
        if (input == null) return;
        String trimmed = input.trim();
        if (trimmed.isEmpty()) return;

        long now = System.currentTimeMillis();
        if (now - lastSendTimestamp < DEBOUNCE_INTERVAL_MS) {
            return; // Debounce ignore
        }

        Boolean currentlyLoading = isLoadingLiveData.getValue();
        if (currentlyLoading != null && currentlyLoading) {
            return; // Busy loading, ignore
        }

        if (messageList.size() >= MAX_MESSAGES_PER_SESSION) {
            isLimitReachedLiveData.setValue(true);
            errorToastLiveData.setValue("Session limit of 20 messages reached.");
            return;
        }

        lastSendTimestamp = now;

        // Add user message
        ChatMessage userMsg = new ChatMessage(trimmed, ChatMessage.TYPE_USER);
        messageList.add(userMsg);
        historyStrings.add("Customer: " + trimmed);
        messagesLiveData.setValue(new ArrayList<>(messageList));

        isLoadingLiveData.setValue(true);

        repository.sendMessage(getApplication(), trimmed, new ArrayList<>(historyStrings), new ChatbotRepository.ChatCallback() {
            @Override
            public void onResponse(String reply, List<Dish> recommendedDishes) {
                isLoadingLiveData.setValue(false);
                ChatMessage botMsg = new ChatMessage(reply, ChatMessage.TYPE_BOT, recommendedDishes);
                messageList.add(botMsg);
                historyStrings.add("Waiter: " + reply);
                messagesLiveData.setValue(new ArrayList<>(messageList));
            }

            @Override
            public void onError(String error) {
                isLoadingLiveData.setValue(false);
                // Silent fallback handling without error toast
            }
        });
    }
}