package com.carequeue.config;

import com.carequeue.dto.response.UserResponse;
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
        return mapper;
    }
}
