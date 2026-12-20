package com.example.quanlydaotao.n6.service;

import java.time.LocalDateTime;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.quanlydaotao.n6.dto.RegistrationDtos.CourseCreateRequest;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.CourseOption;
import com.example.quanlydaotao.n6.entity.CourseLookup;
import com.example.quanlydaotao.n6.repository.CourseLookupRepository;

@Service
public class CourseCatalogService {

    private final CourseLookupRepository courseRepository;

    public CourseCatalogService(CourseLookupRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    @Transactional
    public CourseOption create(CourseCreateRequest request) {
        String code = request.code().trim();
        if (courseRepository.existsByCodeIgnoreCase(code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Mã môn học đã tồn tại.");
        }

        CourseLookup course = new CourseLookup();
        course.setId(UUID.randomUUID());
        course.setCode(code);
        course.setName(request.name().trim());
        course.setCredits(request.credits());
        course.setIsActive(true);
        course.setCreatedAt(LocalDateTime.now());
        CourseLookup saved = courseRepository.save(course);
        return new CourseOption(saved.getId(), saved.getCode(), saved.getName(), saved.getCredits());
    }
}
