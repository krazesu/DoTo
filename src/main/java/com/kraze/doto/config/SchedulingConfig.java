package com.kraze.doto.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;


//Turns on Scheduled methods, such as the due-date reminder job.
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
