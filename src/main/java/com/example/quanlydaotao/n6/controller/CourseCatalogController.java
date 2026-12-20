package com.example.quanlydaotao.n6.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.quanlydaotao.n6.dto.RegistrationDtos.CourseCreateRequest;
import com.example.quanlydaotao.n6.dto.RegistrationDtos.CourseOption;
import com.example.quanlydaotao.n6.service.CourseCatalogService;

@RestController
@RequestMapping("/api/v1/courses")
public class CourseCatalogController {

    private final CourseCatalogService service;

    public CourseCatalogController(CourseCatalogService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CourseOption create(@Valid @RequestBody CourseCreateRequest request) {
        return service.create(request);
    }
}
