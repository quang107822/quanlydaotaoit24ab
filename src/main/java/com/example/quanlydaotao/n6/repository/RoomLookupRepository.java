package com.example.quanlydaotao.n6.repository;

import java.util.UUID;

import com.example.quanlydaotao.n6.entity.RoomLookup;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomLookupRepository extends JpaRepository<RoomLookup, UUID> {
}
