package ma.enset.shop;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ChatController {

    record ChatRequest(@NotBlank @Size(max = 1000) String message) {}

    private final ChatService chat;

    ChatController(ChatService chat) {
        this.chat = chat;
    }

    @PostMapping("/api/chat")
    ChatService.Answer chat(@Valid @RequestBody ChatRequest request) {
        return chat.answer(CurrentUser.get(), request.message());
    }
}
