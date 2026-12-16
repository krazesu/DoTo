package com.kraze.doto.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Slf4j
@Component
@RequiredArgsConstructor
public class DueSoonScheduler {
    private final NotificationService notificationService;

    @Scheduled(cron = "${app.notifications.due-soon-cron:0 0 8 * * *}")
    public void run(){
        try{
            int created = notificationService.createDueSoonNotifications(LocalDate.now());
            log.info("Due-soon job finished {} notification(s) created", created);
        }
        catch(RuntimeException e){
            log.error("Due-soon job failed", e);
        }
    }
}
