package io.roadmap.tasktracker.scheduler;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

@SpringBootApplication
@EnableScheduling
public class SchedulerApplication {

    @Bean
    public Scheduler reportScheduler() {
        return Schedulers.parallel();
    }

	public static void main(String[] args) {
		SpringApplication.run(SchedulerApplication.class, args);
	}

}
