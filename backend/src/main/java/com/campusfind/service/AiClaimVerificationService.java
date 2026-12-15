package com.campusfind.service;

import com.campusfind.entity.ClaimDecision;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AiClaimVerificationService {
    private static final Logger log = LoggerFactory.getLogger(AiClaimVerificationService.class);
    private final ObjectProvider<ChatClient> chatClients;

    public AiClaimVerificationService(ObjectProvider<ChatClient> chatClients) {
        this.chatClients = chatClients;
    }

    public record Evaluation(ClaimDecision decision, String reasoning) {}
    public record QuestionSet(List<String> questions) {}

    public List<String> generateQuestions(String privateDetails) {
        try {
            ChatClient client = chatClients.getIfAvailable();
            if (client == null) return fallbackQuestions();
            QuestionSet result = client.prompt()
                    .user("""
                        Create exactly three concise, non-leading ownership verification questions for this item.
                        Do not disclose answers or include details from the notes in the questions.
                        Return a JSON object with a questions array of strings.
                        Private finder notes: %s
                        """.formatted(privateDetails == null ? "" : privateDetails))
                    .call().entity(QuestionSet.class);
            if (result == null || result.questions() == null || result.questions().size() != 3 ||
                    result.questions().stream().anyMatch(question -> question == null || question.isBlank())) {
                return fallbackQuestions();
            }
            return result.questions();
        } catch (RuntimeException exception) {
            log.warn("AI question generation unavailable; using generic questions: {}", exception.getMessage());
            return fallbackQuestions();
        }
    }

    public Evaluation evaluate(String privateDetails, List<String> questions, List<String> answers) {
        try {
            ChatClient client = chatClients.getIfAvailable();
            if (client == null) return humanReview("AI verification is unavailable.");
            Evaluation result = client.prompt()
                    .user("""
                        Assess whether claimant answers provide credible, specific ownership evidence.
                        APPROVED requires specific evidence matching private notes. REJECTED requires clear
                        contradictions. Use NEEDS_HUMAN_REVIEW when uncertain. Do not reveal private notes
                        in reasoning. Return decision (APPROVED, REJECTED, or NEEDS_HUMAN_REVIEW) and brief
                        reasoning.
                        Private finder notes: %s
                        Questions: %s
                        Claimant answers: %s
                        """.formatted(privateDetails == null ? "" : privateDetails, questions, answers))
                    .call().entity(Evaluation.class);
            if (result == null || result.decision() == null || result.decision() == ClaimDecision.PENDING)
                return humanReview("AI verification was inconclusive.");
            return new Evaluation(result.decision(), safeReason(result.reasoning()));
        } catch (RuntimeException exception) {
            log.warn("AI claim verification unavailable; requesting human review: {}", exception.getMessage());
            return humanReview("AI verification is unavailable.");
        }
    }

    private Evaluation humanReview(String reason) {
        return new Evaluation(ClaimDecision.NEEDS_HUMAN_REVIEW, reason);
    }

    private List<String> fallbackQuestions() {
        return List.of("What unique mark or detail was on or inside the item?",
                "Where exactly did you last use or see the item?",
                "What accessory or nearby object is most strongly associated with it?");
    }

    private String safeReason(String value) {
        return value == null || value.isBlank() ? "Verification decision recorded."
                : value.substring(0, Math.min(500, value.length()));
    }
}
