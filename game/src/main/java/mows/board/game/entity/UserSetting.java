package mows.board.game.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserSetting {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    private Boolean isMuted;
    private Double volume;

    @Builder
    public UserSetting(User user, Boolean isMuted, Double volume) {
        this.user = user;
        this.isMuted = isMuted != null ? isMuted : false;
        this.volume = volume != null ? volume : 0.5;
    }

    // 설정을 업데이트하는 도메인 로직
    public void update(Boolean isMuted, Double volume) {
        if (isMuted != null) this.isMuted = isMuted;
        if (volume != null) this.volume = volume;
    }
}