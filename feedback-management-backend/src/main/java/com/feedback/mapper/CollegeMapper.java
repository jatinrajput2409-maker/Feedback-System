package com.feedback.mapper;

import com.feedback.dto.response.CollegeResponse;
import com.feedback.entity.College;
import org.springframework.stereotype.Component;

@Component
public class CollegeMapper {

    public CollegeResponse toResponse(College college, long adminCount, long formCount) {
        return new CollegeResponse(
                college.getId(),
                college.getName(),
                college.getCode(),
                college.getEmail(),
                college.getPhone(),
                college.getAddress(),
                college.getCity(),
                college.getState(),
                college.getCountry(),
                college.getWebsite(),
                college.getLogoUrl(),
                college.getStatus(),
                adminCount,
                formCount,
                college.getCreatedAt(),
                college.getUpdatedAt()
        );
    }
}
