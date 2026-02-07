package mows.board.game.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "user_setting")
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

    private Boolean bgmEnabled;
    private Boolean sfxEnabled;

    @Builder
    public UserSetting(User user, Boolean isMuted, Double volume, Boolean bgmEnabled, Boolean sfxEnabled) {
        this.user = user;
        this.isMuted = isMuted != null ? isMuted : false;
        this.volume = volume != null ? volume : 0.5;
        this.bgmEnabled = bgmEnabled != null ? bgmEnabled : true;
        this.sfxEnabled = sfxEnabled != null ? sfxEnabled : true;
    }

    public void update(Boolean isMuted, Double volume) {
        if (isMuted != null) this.isMuted = isMuted;
        if (volume != null) this.volume = volume;
    }
}