package com.example.quanlydaotao.n6.repository;

import java.time.LocalDateTime;
public interface SectionScheduleSummary {

    String getCourseSectionId();

    Integer getDayOfWeek();

    Integer getStartPeriod();

    Integer getEndPeriod();

    LocalDateTime getFirstDate();

    LocalDateTime getLastDate();

    String getLecturerCode();

    String getLecturerName();

    String getRoomCode();

    String getRoomName();

    Long getSessionCount();
}
