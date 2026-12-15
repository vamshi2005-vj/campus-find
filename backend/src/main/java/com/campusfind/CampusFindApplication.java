package com.campusfind;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.nio.file.Files;
import java.nio.file.Path;

@SpringBootApplication
@EnableAsync
@EnableScheduling
public class CampusFindApplication {

	public static void main(String[] args) {
		Path envDirectory = Files.exists(Path.of(".env")) ? Path.of(".") : Path.of("..");
		var dotenv = Dotenv.configure()
				.directory(envDirectory.toAbsolutePath().normalize().toString())
				.ignoreIfMissing()
				.load();
		dotenv.entries().forEach(entry -> {
			if (System.getenv(entry.getKey()) == null && System.getProperty(entry.getKey()) == null) {
				System.setProperty(entry.getKey(), entry.getValue());
			}
		});
		if (System.getenv("AI_CHAT_MODEL") == null && System.getProperty("AI_CHAT_MODEL") == null) {
			String apiKey = System.getenv("GEMINI_API_KEY");
			if (apiKey == null || apiKey.isBlank()) apiKey = dotenv.get("GEMINI_API_KEY");
			System.setProperty("AI_CHAT_MODEL", apiKey == null || apiKey.isBlank() ? "none" : "google-genai");
		}
		SpringApplication.run(CampusFindApplication.class, args);
	}

}
