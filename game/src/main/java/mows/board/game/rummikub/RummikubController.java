package mows.board.game.rummikub;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import mows.board.game.entity.User;
import mows.board.game.repository.UserRepository;

@RestController
@RequestMapping("/api/rummikub")
@RequiredArgsConstructor
public class RummikubController {
    private final RummikubService rummikubService;
    private final UserRepository userRepository;

    @PostMapping("/{roomId}/submit")
    public ResponseEntity<Void> submit(@PathVariable Long roomId, @RequestBody RummikubSubmitRequest request) {
        rummikubService.submitTurn(roomId, request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{roomId}/draw")
    public ResponseEntity<Void> draw(@PathVariable Long roomId, @AuthenticationPrincipal String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        rummikubService.drawTile(roomId, user.getNickname());
        return ResponseEntity.ok().build();
    }
}
