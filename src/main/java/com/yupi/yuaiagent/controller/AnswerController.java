package com.yupi.yuaiagent.controller;

import com.yupi.yuaiagent.dto.AnswerRequest;
import com.yupi.yuaiagent.interaction.PendingQuestionStore;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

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

    /**
     * 查询当前待回答的 askHuman 问题。
     * <p>
     * 供一次性同步接口（如 /ai/super_agent/chat）的前端轮询：
     * 工作流执行中若 Agent 提问，前端通过该接口感知并展示回答入口。
     *
     * @return 200 + {questionId, question}；无待回答问题时 204
     */
    @GetMapping("/pending")
    public ResponseEntity<Map<String, String>> pending() {
        return pendingQuestionStore.current()
                .map(q -> ResponseEntity.ok(Map.of(
                        "questionId", q.id(),
                        "question", q.question())))
                .orElseGet(() -> ResponseEntity.noContent().build());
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
