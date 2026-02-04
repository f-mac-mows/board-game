package mows.board.game;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import jakarta.annotation.PostConstruct;

@SpringBootApplication()
public class BoardGameApplication {

	@PostConstruct
    public void started() {
        // 애플리케이션의 기본 시간대를 KST로 설정
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
    }
	
	public static void main(String[] args) {
		SpringApplication.run(BoardGameApplication.class, args);
	}

}
