package com.railrush.service.impl;

import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.railrush.common.constant.OrderConstant;
import com.railrush.common.constant.RedisKeyConstant;
import com.railrush.common.result.Result;
import com.railrush.common.util.JwtUtil;
import com.railrush.common.util.RegexUtils;
import com.railrush.common.util.UserContext;
import com.railrush.mapper.AuthMapper;
import com.railrush.pojo.dto.AuthDTO;
import com.railrush.pojo.dto.PasswordDTO;
import com.railrush.pojo.entity.Order;
import com.railrush.pojo.entity.User;
import com.railrush.pojo.vo.AuthProfileVO;
import com.railrush.pojo.vo.AuthVO;
import com.railrush.pojo.vo.Stats;
import com.railrush.service.AuthService;
import com.railrush.service.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class AuthServiceImpl extends ServiceImpl<AuthMapper, User> implements AuthService {

    @Autowired
    private OrderService orderService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    public AuthServiceImpl(JwtUtil jwtUtil){
        this.jwtUtil = jwtUtil;
    }

    @Override
    public Result login(AuthDTO authDTO) {
        String phone = authDTO.getPhone();
        String code = authDTO.getCode();
        //校验手机号
        if(RegexUtils.isPhoneInvalid(phone)){
            log.info("手机号格式无效");
            return Result.fail("手机号格式无效");
        }
        User auth = query().eq("phone", phone).one();
        if (auth == null) {
            log.info("用户不存在");
            return Result.fail("用户不存在");
        }
        String authCode=auth.getPassword();
        String authPhone=auth.getPhone();
        String authRole=auth.getRole();
        if(authCode.length() < 6){
            return Result.fail("密码长度不能少于6位");
        }
        if (!BCrypt.checkpw(code, authCode)) {
            log.info("密码错误");
            return Result.fail("密码错误");
        }
        AuthVO authVO = new AuthVO();
        BeanUtils.copyProperties(auth, authVO);
        //生成token
        String accessToken = jwtUtil.generateAccessToken(auth.getId(), authPhone, authRole);
        String refreshToken= jwtUtil.generateRefreshToken(auth.getId());
        authVO.setAccessToken(accessToken);
        authVO.setRefreshToken(refreshToken);
        String refreshKey=RedisKeyConstant.REFRESH_TOKEN_KEY + auth.getId();
        stringRedisTemplate.opsForValue().set(refreshKey,refreshToken,
                jwtUtil.getRefreshExpiration(), TimeUnit.MILLISECONDS);
        //登录成功后缓存用户基本信息，减少后续用户信息查询的DB压力
        cacheUserInfo(auth);
        return Result.ok(authVO);
    }

    /**
     * 缓存用户基本信息（不含密码），TTL与refreshToken生命周期对齐
     */
    private void cacheUserInfo(User user){
        try {
            User cacheUser = new User();
            BeanUtils.copyProperties(user, cacheUser);
            cacheUser.setPassword(null);//不缓存密码
            stringRedisTemplate.opsForValue().set(
                    RedisKeyConstant.AUTH_INFO_CACHE_PREFIX + user.getId(),
                    objectMapper.writeValueAsString(cacheUser),
                    jwtUtil.getRefreshExpiration(), TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            log.warn("用户信息缓存写入失败", e);
        }
    }

    /**
     * 获取用户信息缓存，未命中或解析失败返回null
     */
    private User getUserInfoCache(Long userId){
        String cache = stringRedisTemplate.opsForValue().get(RedisKeyConstant.AUTH_INFO_CACHE_PREFIX + userId);
        if (cache != null) {
            try {
                return objectMapper.readValue(cache, User.class);
            } catch (Exception e) {
                log.warn("用户信息缓存解析失败", e);
            }
        }
        return null;
    }

    @Override
    public Result getAuth() {
        Long authId= UserContext.getUserId();//获取当前用户id
        if(authId == null){
            return Result.fail("用户不存在");
        }
        String authCacheKey = RedisKeyConstant.AUTH_CACHE_KEY + authId;
        String authCache = stringRedisTemplate.opsForValue().get(authCacheKey);
        if (authCache != null){
            try {
                AuthProfileVO authProfileVO = objectMapper.readValue(authCache, AuthProfileVO.class);
                return Result.ok(authProfileVO);
            } catch (Exception e) {
                log.warn("缓存数据解析失败", e);
            }
        }
        User auth = query().eq("id", authId).one();
        AuthProfileVO authProfileVO = new AuthProfileVO();
        BeanUtils.copyProperties(auth, authProfileVO);
        Stats stats = new Stats();
        //获取总购票数和总消费金额以及出行次数
        List<Order> orders = orderService.query()
                .eq("user_id", authId)
                .eq("status", OrderConstant.ORDER_STATUS_PAID)
                .list();
        BigDecimal totalSpent = orders.stream()
                .map(Order::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Integer totalSeats=orders.stream()
                .map(order -> order.getSeatCount())
                .reduce(0,Integer::sum);
        //设置总购票数和总消费金额以及出行次数
        stats.setTotalSeats(totalSeats);
        stats.setTotalSpent(totalSpent);
        stats.setTraveled(orders.size());
        authProfileVO.setStats(stats);

        try {
            int ttl=RedisKeyConstant.LIST_CACHE_EXPIRE_TIME
                    + ThreadLocalRandom.current().nextInt(60 * 2);//+0~2分钟
            stringRedisTemplate.opsForValue().set(authCacheKey, objectMapper.writeValueAsString(authProfileVO),
                    ttl, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("缓存数据写入失败", e);
        }
        return Result.ok(authProfileVO);
    }

    @Override
    public Result updateAuth(AuthDTO authDTO) {
        if(authDTO == null){
            return Result.fail("参数不能为空");
        }
        Long userId=UserContext.getUserId();
        User user = query().eq("id", userId).one();
        if (user == null) {
            return Result.fail("用户不存在");
        }
        String nickname = authDTO.getNickname();
        if(nickname==null || nickname.isEmpty()) return Result.fail("昵称不能为空");
        String phone = authDTO.getPhone();
        if(phone==null || phone.isEmpty()) return Result.fail("手机号不能为空");
        if(RegexUtils.isPhoneInvalid(phone)){
            return Result.fail("手机号格式无效");
        }
        String email = authDTO.getEmail();
        if(RegexUtils.isEmailInvalid(email) && email != null && !email.isEmpty()){
            return Result.fail("邮箱格式无效");
        }
        BeanUtils.copyProperties(authDTO, user);
        user.setUpdatedAt(LocalDateTime.now());
        updateById(user);
        stringRedisTemplate.delete(RedisKeyConstant.AUTH_CACHE_KEY + userId);
        stringRedisTemplate.delete(RedisKeyConstant.AUTH_INFO_CACHE_PREFIX + userId);
        return Result.ok("更新成功");
    }

    @Override
    public Result register(AuthDTO authDTO) {
        if(authDTO == null){
            return Result.fail("参数不能为空");
        }
        String nickname = authDTO.getNickname();
        if(nickname==null || nickname.isEmpty()){
            return Result.fail("昵称不能为空");
        }
        String phone = authDTO.getPhone();
        if(phone==null || phone.isEmpty()){
            return Result.fail("手机号不能为空");
        }
        if(RegexUtils.isPhoneInvalid(phone)){
            return Result.fail("手机号格式无效");
        }
        if(query().eq("phone", phone).one() != null){
            throw new RuntimeException("手机号已存在");
        }
        String code= authDTO.getCode();
        if(code==null || code.isEmpty()){
            return Result.fail("密码不能为空");
        }
        if(code.length() < 6){
            return Result.fail("密码长度不能少于6位");
        }
        String email = authDTO.getEmail();
        if(RegexUtils.isEmailInvalid(email) && email != null && !email.isEmpty()){
            return Result.fail("邮箱格式无效");
        }
        String verifyCode=authDTO.getVerifyCode();
        String cacheVerifyCode = stringRedisTemplate.opsForValue().get(RedisKeyConstant.VERIFY_CODE_KEY + phone);
        if(cacheVerifyCode == null){
            return Result.fail("验证码已过期");
        }
        if (!cacheVerifyCode.equals(verifyCode)) {
            return Result.fail("验证码错误");
        }
        User auth = new User();
        auth.setNickname(nickname);
        auth.setPhone(phone);
        auth.setPassword(BCrypt.hashpw(code));
        auth.setEmail(email);
        auth.setRole("user");
        auth.setCreatedAt(LocalDateTime.now());
        auth.setUpdatedAt(LocalDateTime.now());
        save(auth);
        return Result.ok("注册成功");
    }

    /**
     * 发送验证码
     */
    @Override
    public Result sendVerifyCode(String phone) {
        if(phone == null || phone.isEmpty()){
            return Result.fail("手机号不能为");
        }
        if(RegexUtils.isPhoneInvalid(phone)){
            return Result.fail("手机号格式无效");
        }
        if(query().eq("phone", phone).one() != null){
            throw new RuntimeException("手机号已存在");
        }
        String verifyCode = String.format("%04d", ThreadLocalRandom.current().nextInt(1000, 10000));
        stringRedisTemplate.opsForValue().set(RedisKeyConstant.VERIFY_CODE_KEY + phone, verifyCode, 60, TimeUnit.SECONDS);
        log.info("验证码已发送，手机号：{}，验证码：{}", phone, verifyCode);
        return Result.ok("验证码已发送");
    }

    /**
     * 刷新token
     */
    @Override
    public Result refresh(String refreshToken) {
        if(refreshToken == null || refreshToken.isEmpty()){
            return Result.fail("refreshToken不能为空");
        }
        if(!jwtUtil.validateToken(refreshToken)){
            return Result.fail("refreshToken已过期,请重新登录");
        }
        String tokenType;
        try{
            tokenType= jwtUtil.getTokenType(refreshToken);
        }catch (Exception e){
            return Result.fail("refreshToken无效");
        }
        if(!"refresh".equals(tokenType)){
            return Result.fail("Token类型错误");
        }
        Long userId = jwtUtil.getUserId(refreshToken);
        String refreshKey=RedisKeyConstant.REFRESH_TOKEN_KEY + userId;
        String tokenCache=stringRedisTemplate.opsForValue().get(refreshKey);
        if(tokenCache == null||!tokenCache.equals(refreshToken)){
            return Result.fail("refreshToken已过期,请重新登录");
        }
        //优先读用户信息缓存，未命中再查DB并回填
        User user = getUserInfoCache(userId);
        if(user == null){
            user = query().eq("id", userId).one();
            if(user == null){
                return Result.fail("用户不存在");
            }
            cacheUserInfo(user);
        }
        String newAccessToken= jwtUtil.generateAccessToken(user.getId(), user.getPhone(), user.getRole());
        String newRefreshToken= jwtUtil.generateRefreshToken(user.getId());
        stringRedisTemplate.opsForValue().set(refreshKey,newRefreshToken,
                jwtUtil.getAccessExpiration()*2, TimeUnit.MILLISECONDS);
        AuthVO authVO = new AuthVO();
        authVO.setAccessToken(newAccessToken);
        authVO.setRefreshToken(newRefreshToken);
        authVO.setNickname(user.getNickname());
        authVO.setPhone(user.getPhone());
        authVO.setEmail(user.getEmail());
        authVO.setRole(user.getRole());
        return Result.ok(authVO);
    }

    @Override
    public Result logout() {
        Long userId=UserContext.getUserId();
        if(userId != null){
            stringRedisTemplate.delete(RedisKeyConstant.REFRESH_TOKEN_KEY + userId);
            stringRedisTemplate.delete(RedisKeyConstant.AUTH_INFO_CACHE_PREFIX + userId);
        }
        return Result.ok("退出成功");
    }

    @Override
    public Result changePassword(PasswordDTO passwordDTO) {
        if (passwordDTO == null || passwordDTO.getOldPwd() == null || passwordDTO.getNewPwd() == null) {
            return Result.fail("参数不能为空");
        }
        if (passwordDTO.getNewPwd().length() < 6) {
            return Result.fail("新密码长度不能少于6位");
        }
        Long userId = UserContext.getUserId();
        User user = query().eq("id", userId).one();
        if (user == null) {
            return Result.fail("用户不存在");
        }
        if (!BCrypt.checkpw(passwordDTO.getOldPwd(), user.getPassword())) {
            return Result.fail("旧密码错误");
        }
        user.setPassword(BCrypt.hashpw(passwordDTO.getNewPwd()));
        updateById(user);
        stringRedisTemplate.delete(RedisKeyConstant.AUTH_CACHE_KEY + userId);
        stringRedisTemplate.delete(RedisKeyConstant.AUTH_INFO_CACHE_PREFIX + userId);
        // 清除 refreshToken，强制所有终端重新登录，防止旧令牌被盗后继续使用
        stringRedisTemplate.delete(RedisKeyConstant.REFRESH_TOKEN_KEY + userId);
        return Result.ok("密码修改成功");
    }
}
