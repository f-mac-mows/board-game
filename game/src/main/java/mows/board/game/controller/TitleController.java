package mows.board.game.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import mows.board.game.dto.TitleDto;
import mows.board.game.entity.User;
import mows.board.game.repository.UserRepository;
import mows.board.game.repository.UserTitleRepository;
import mows.board.game.service.TitleService;

@RestController
@RequestMapping("/api/v1/titles")
@RequiredArgsConstructor
public class TitleController {

    private final TitleService titleService;
    private final UserTitleRepository userTitleRepository;
    private final UserRepository userRepository;

    @GetMapping
    public ResponseEntity<List<TitleDto.Response>> getMyTitles(@AuthenticationPrincipal String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        List<TitleDto.Response> titles = userTitleRepository.findAllByUserId(user.getId())
                .stream().map(TitleDto.Response::from).toList();
        return ResponseEntity.ok(titles);
    }

    @PostMapping("/{code}/equip")
    public ResponseEntity<Void> equipTitle(@AuthenticationPrincipal String email, @PathVariable String code) {
        User user = userRepository.findByEmail(email).orElseThrow();
        titleService.equipTitle(user.getId(), code);
        return ResponseEntity.ok().build();
    }
}
