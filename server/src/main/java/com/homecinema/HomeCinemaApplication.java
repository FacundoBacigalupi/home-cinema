package com.homecinema;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.File;

@SpringBootApplication
@EnableScheduling
@EnableAsync
public class HomeCinemaApplication {
    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(HomeCinemaApplication.class);
        // The database is opened while the context starts, so its folder has to exist before that.
        app.addListeners((ApplicationListener<ApplicationEnvironmentPreparedEvent>) event -> {
            String path = event.getEnvironment().getProperty("homecinema.database.path", "./data/homecinema.db");
            File parent = new File(path).getAbsoluteFile().getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
                throw new IllegalStateException("Cannot create the database folder: " + parent);
            }
        });
        app.run(args);
    }
}
