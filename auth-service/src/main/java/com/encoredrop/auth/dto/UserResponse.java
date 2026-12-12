package com.encoredrop.auth.dto;

import com.encoredrop.auth.entity.Role;
import com.encoredrop.auth.entity.User;
 
import java.util.UUID;
 

public record UserResponse(UUID id , String email , String fullName , Role role) {
    public static UserResponse  from(User user){
         return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole());
    }
}
