package com.zwzl;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 城轨应急演练考核系统 启动类 */
@SpringBootApplication
@EnableScheduling
public class RailDrillApplication {
    public static void main(String[] args) {
        SpringApplication.run(RailDrillApplication.class, args);
    }
}
