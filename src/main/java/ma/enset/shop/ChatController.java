package ma.enset.shop;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;

@RestController
public class ChatController {

    record ChatRequest(@NotBlank @Size(max = 1000) String message) {}

    private final RateLimiter messages = new RateLimiter(20, Duration.ofMinutes(10));
    private final ChatService chat;

    ChatController(ChatService chat) {
        this.chat = chat;
    }

    @PostMapping("/api/chat")
    ChatService.Answer chat(@Valid @RequestBody ChatRequest request) {
        CurrentUser user = CurrentUser.get();
        if (!messages.tryAcquire(user.username())) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }
        return chat.answer(user, request.message());
    }
}
