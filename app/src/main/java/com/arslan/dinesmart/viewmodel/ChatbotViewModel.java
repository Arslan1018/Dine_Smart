package com.arslan.dinesmart.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.arslan.dinesmart.model.ChatMessage;
import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.repository.ChatbotRepository;

import java.util.ArrayList;
import java.util.List;

public class ChatbotViewModel extends ViewModel {

    private static final int MAX_MESSAGES_PER_SESSION = 20;

    private final ChatbotRepository repository;

    private final MutableLiveData<List<ChatMessage>> messagesLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> isLoadingLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorToastLiveData = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isLimitReachedLiveData = new MutableLiveData<>(false);

    private final List<ChatMessage> messageList = new ArrayList<>();
    private final List<String> historyStrings = new ArrayList<>();

    public ChatbotViewModel() {
        this.repository = new ChatbotRepository();
        // Add initial greeting message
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

        if (messageList.size() >= MAX_MESSAGES_PER_SESSION) {
            isLimitReachedLiveData.setValue(true);
            errorToastLiveData.setValue("Session limit of 20 messages reached.");
            return;
        }

        Boolean currentlyLoading = isLoadingLiveData.getValue();
        if (currentlyLoading != null && currentlyLoading) {
            return; // Busy, ignore send
        }

        // Add user message
        ChatMessage userMsg = new ChatMessage(trimmed, ChatMessage.TYPE_USER);
        messageList.add(userMsg);
        historyStrings.add("Customer: " + trimmed);
        messagesLiveData.setValue(new ArrayList<>(messageList));

        isLoadingLiveData.setValue(true);

        repository.sendMessage(trimmed, new ArrayList<>(historyStrings), new ChatbotRepository.ChatCallback() {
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
                errorToastLiveData.setValue("Waiter is busy, try again. (" + error + ")");
                ChatMessage fallbackMsg = new ChatMessage("Sorry, I'm having trouble connecting right now. Please try again in a moment!", ChatMessage.TYPE_BOT);
                messageList.add(fallbackMsg);
                messagesLiveData.setValue(new ArrayList<>(messageList));
            }
        });
    }
}