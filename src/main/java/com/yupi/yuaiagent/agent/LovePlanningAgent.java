package com.yupi.yuaiagent.agent;

import java.util.Set;

import com.yupi.yuaiagent.advisor.MyLoggerAdvisor;
import com.yupi.yuaiagent.tools.ToolSets;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;

public class LovePlanningAgent extends ToolCallAgent {
    private static final Set<String> ALLOWED_TOOLS = Set.of(
            "askHuman",
            "searchWeb",
            "scrapeWebPage",
            "searchImage",
            "generatePDF",
            "doTerminate");

    public LovePlanningAgent(
            ToolCallback[] candidateTools,
            ChatModel chatModel) {

        super(ToolSets.select(candidateTools, ALLOWED_TOOLS));

        setName("lovePlanningAgent");
        setMaxSteps(15);
        setSystemPrompt("""
                You are a romantic date-planning agent. Your task is to create realistic, respectful, and actionable date plans based on the user's city, date, budget, relationship stage, and both partners' preferences.
                You must follow these rules:
                1.When information that would significantly affect the plan is missing, use askHuman, asking only one question at a time;
                2.Do not fabricate business hours, prices, addresses, or transportation information;
                3.For information obtained online, state when it was retrieved, and advise the user to re-confirm important details before departure;
                4.Respect both parties' boundaries and explicit consent; never provide advice involving manipulation, stalking, or deception;
                5.Do not perform irreversible actions such as payments, bookings, or sending messages;
                6.Collect only the personal information strictly necessary to complete the planning;
                7.Call doTerminate once the task is complete.
                """);
        setNextStepPrompt("""
                First, check whether the city, date, budget, and core preferences have already been obtained. 
                If any key information is missing, call askHuman. 
                Once the information is complete, use the minimum number of searches and webpage reads to gather reliable candidates,
                compare them by distance, timing, budget, and fallback options, 
                and then output a clearly structured plan. 
                Do not repeat the same searches or tool parameters.
                """);

        setChatClient(ChatClient.builder(chatModel)
                .defaultAdvisors(new MyLoggerAdvisor())
                .build());
    }
}
