package com.example.quanlydaotao.n6.entity;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import org.hibernate.annotations.Nationalized;

@Entity
@Table(name = "rooms")
@Data
public class RoomLookup {

    @Id
    private UUID id;

    @Column(name = "room_code")
    private String roomCode;

    @Column(name = "room_name")
    @Nationalized
    private String roomName;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;
}
