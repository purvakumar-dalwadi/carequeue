package com.carequeue.mapper;

import com.carequeue.dto.response.UserResponse;
import com.carequeue.entity.Role;
import com.carequeue.entity.User;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UserMapper {
    private final ModelMapper modelMapper;

    public UserResponse toResponse(User user) {
        UserResponse response = modelMapper.map(user, UserResponse.class);
        List<String> roleNames = user.getRoles().stream()
                .map(Role::getName)
                .map(Enum::name)
                .sorted()
                .toList();
        response.setRoles(roleNames);
        return response;
    }
}
