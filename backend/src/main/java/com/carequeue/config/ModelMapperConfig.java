package com.carequeue.config;

import com.carequeue.dto.response.DoctorResponse;
import com.carequeue.dto.response.DoctorScheduleResponse;
import com.carequeue.dto.response.ScheduleExceptionResponse;
import com.carequeue.dto.response.UserResponse;
import com.carequeue.entity.Doctor;
import com.carequeue.entity.DoctorSchedule;
import com.carequeue.entity.ScheduleException;
import com.carequeue.entity.User;
import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ModelMapperConfig {

    @Bean
    public ModelMapper modelMapper() {
        ModelMapper mapper = new ModelMapper();
        mapper.getConfiguration().setMatchingStrategy(MatchingStrategies.STRICT);
        mapper.typeMap(User.class, UserResponse.class).addMappings(m -> {
            m.map(User::getFullName, UserResponse::setName);
            m.map(User::getAccountStatus, UserResponse::setStatus);
        });
        mapper.typeMap(Doctor.class, DoctorResponse.class).addMappings(m -> {
            m.map(src -> src.getUser().getId(), DoctorResponse::setUserId);
            m.map(src -> src.getUser().getFullName(), DoctorResponse::setFullName);
            m.map(src -> src.getUser().getEmail(), DoctorResponse::setEmail);
            m.map(src -> src.getSpecialty().getId(), DoctorResponse::setSpecialtyId);
            m.map(src -> src.getSpecialty().getName(), DoctorResponse::setSpecialtyName);
        });
        mapper.typeMap(DoctorSchedule.class, DoctorScheduleResponse.class).addMappings(m ->
                m.map(src -> src.getDoctor().getId(), DoctorScheduleResponse::setDoctorId)
        );
        mapper.typeMap(ScheduleException.class, ScheduleExceptionResponse.class).addMappings(m ->
                m.map(src -> src.getDoctor().getId(), ScheduleExceptionResponse::setDoctorId)
        );
        return mapper;
    }
}
