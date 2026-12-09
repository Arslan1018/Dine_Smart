package com.arslan.dinesmart;

import com.arslan.dinesmart.util.ChatbotSelfTest;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ChatbotEngineTest {

    @Test
    public void testChatbotEngineAndParser() {
        ChatbotSelfTest.TestResult result = ChatbotSelfTest.runSelfTest(null, null);
        System.out.println("Chatbot Self-Test Output: " + result.passed + "/" + result.total + " PASSED.");
        if (!result.failures.isEmpty()) {
            for (String f : result.failures) {
                System.err.println(f);
            }
        }
        assertTrue("Expected at least 35 test cases to pass, got " + result.passed + "/" + result.total, result.passed >= 35);
    }
}