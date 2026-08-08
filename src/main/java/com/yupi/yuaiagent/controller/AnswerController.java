package com.yupi.yuaiagent.controller;

import com.yupi.yuaiagent.dto.AnswerRequest;
import com.yupi.yuaiagent.interaction.PendingQuestionStore;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户回答 askHuman 问题的接口。
 */
@RestController
@RequestMapping("/questions")
public class AnswerController {

    private final PendingQuestionStore pendingQuestionStore;

    public AnswerController(PendingQuestionStore pendingQuestionStore) {
        this.pendingQuestionStore = pendingQuestionStore;
    }

    @PostMapping("/{questionId}/answer")
    public ResponseEntity<String> answer(
            @PathVariable String questionId,
            @RequestBody AnswerRequest request) {

        boolean answered = pendingQuestionStore.answer(questionId, request.answer());
        if (!answered) {
            return ResponseEntity.status(HttpStatus.GONE)
                    .body("问题不存在或已超时");
        }
        return ResponseEntity.ok("已收到回答");
    }
}
