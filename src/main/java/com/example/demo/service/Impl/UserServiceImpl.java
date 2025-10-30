package com.example.demo.service.Impl;

import com.example.demo.common.BloomFilterService;
import com.example.demo.dto.UserDTO;
import com.example.demo.entity.UserEntity;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static String USER_KEY = "user:";
    @Autowired
    private BloomFilterService bloomFilterService;
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    @Autowired
    private UserRepository userRepository;

    @Override
    public UserDTO getUser(String userId) {
        if (!bloomFilterService.mightExist("t_user", userId)) {
            System.out.println("该用户不存在");
            return null;
        }
        UserDTO user = (UserDTO) redisTemplate.opsForValue().get(USER_KEY + userId);
        if (user != null) {
            return user;
        }
        UserEntity userEntity = userRepository.selectUserByUserId(userId);
        if (userEntity != null) {
            System.out.println("布隆过滤器判断错，发生缓存击穿");
            UserDTO userDto = new UserDTO();
            BeanUtils.copyProperties(userEntity, userDto);
            redisTemplate.opsForValue().set(USER_KEY + userId, userDto);
            return userDto;
        } else {
            System.out.println("布隆过滤器判断错，发生缓存穿透");
            return null;
        }
    }

    @Override
    public void insertUser(UserDTO userDto) {
        UserEntity user = new UserEntity();
        BeanUtils.copyProperties(userDto, user);
        userRepository.insertUser(user);
    }

    @Override
    public void updateUser(UserDTO userDto) {
        UserEntity user = new UserEntity();
        BeanUtils.copyProperties(userDto, user);
        userRepository.updateUser(user);
    }
}
