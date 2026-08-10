package com.yupi.yuaiagent.interaction;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PendingQuestionStoreTest {

    @Test
    void currentShouldReturnCreatedQuestion() {
        PendingQuestionStore store = new PendingQuestionStore();

        assertTrue(store.current().isEmpty());

        PendingQuestionStore.PendingQuestion question = store.create("周末有什么安排？");

        assertTrue(store.current().isPresent());
        assertEquals(question.id(), store.current().get().id());
        assertEquals("周末有什么安排？", store.current().get().question());
    }

    @Test
    void currentShouldBeEmptyAfterAnswered() {
        PendingQuestionStore store = new PendingQuestionStore();
        PendingQuestionStore.PendingQuestion question = store.create("问题");

        assertTrue(store.answer(question.id(), "回答"));
        assertTrue(store.current().isEmpty());
    }
}
