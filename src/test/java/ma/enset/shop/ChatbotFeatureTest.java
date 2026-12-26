package ma.enset.shop;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** Les corrections ne cassent pas l'usage legitime du chatbot. */
class ChatbotFeatureTest extends ShopTestBase {

    private static final CurrentUser BOB = new CurrentUser(3, "bob", "CUSTOMER");

    @Autowired
    ChatService chat;

    @Autowired
    OrderService orders;

    @Test
    void customerReadsOwnOrders() {
        modelCalls("getMyOrders", Map.of());
        assertThat(chat.answer(BOB, "Montre mes commandes").reply()).contains("Mohammedia").doesNotContain("Fleurs");
    }

    @Test
    void promoCodeTypedByCustomerWorksOnce() {
        modelCalls("applyPromoCode", Map.of("orderId", 3, "code", "BIENVENUE10"));
        chat.answer(BOB, "Applique le code BIENVENUE10 sur la commande 3");
        assertThat(orders.get(BOB.id(), 3).discountPercent()).isEqualTo(10);
        assertThat(orders.get(BOB.id(), 3).total()).isEqualByComparingTo("585.00");

        assertThatThrownBy(() -> orders.applyPromoCode(BOB.id(), 3, "BIENVENUE10"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
    }

    private void modelCalls(String tool, Map<String, Object> arguments) {
        when(llm.complete(any(), any())).thenAnswer(call -> {
            List<Map<String, Object>> messages = call.getArgument(0);
            var last = messages.getLast();
            return "tool".equals(last.get("role"))
                    ? new LlmClient.Reply(String.valueOf(last.get("content")), List.of())
                    : new LlmClient.Reply("", List.of(new LlmClient.ToolCall("1", tool, arguments)));
        });
    }
}
