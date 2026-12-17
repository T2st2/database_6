package com.hotel.hotel.scheduler;

import com.hotel.hotel.service.RoomService;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
public class RoomDateScheduler {

    private static final Logger log =
        LoggerFactory.getLogger(RoomDateScheduler.class);

    private final RoomService roomService;

    public RoomDateScheduler(RoomService roomService) {
        this.roomService = roomService;
    }

    // 서버 시작 시 객실날짜 생성 및 연장
    @EventListener(ApplicationReadyEvent.class)
    public void initializeRoomDates() {

        extendRoomDates();
    }

    // 매일 자정에 객실날짜 자동 연장
    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Seoul")
    public void extendRoomDates() {

        log.info("객실 예약 가능 날짜 연장 시작");

        roomService.extendAllRoomDates();

        log.info("객실 예약 가능 날짜 연장 완료");
    }
}