package com.bank.transfer;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * 安全工具类
 * 提供加密、签名、Token 生成、密码哈希等功能
 *
 * ⚠️  本文件为 Claude Code Demo 2「代码安全审计」教学用途
 *     故意植入多处安全漏洞，请勿用于生产环境！
 */
public class SecurityUtil {

    // ========================================================
    // 🔴 Bug 3: 硬编码密钥（高危）
    // 四个密钥 / Token 全部明文写死在代码中。
    // 一旦代码库（含历史提交）被访问，所有密钥立刻失效且需紧急轮换。
    //
    // 正确做法：
    //   1. 环境变量：System.getenv("API_SECRET_KEY")
    //   2. Spring Cloud Config / Nacos 配置中心
    //   3. AWS Secrets Manager / HashiCorp Vault
    // ========================================================
    private static final String API_SECRET_KEY   = "abc123!@#";
    private static final String JWT_SIGNING_KEY  = "mySecretKey2024_DO_NOT_SHARE";
    private static final String AES_ENCRYPTION_KEY = "1234567890abcdef";
    private static final String SMS_API_TOKEN    = "sk-sms-a8f3b2e1d9c7456fab12cd34ef567890";

    // ----------------------------------------------------------------
    // API 签名
    // ----------------------------------------------------------------

    /**
     * 生成 API 请求签名
     *
     * @param data 待签名数据
     * @return 签名字符串
     */
    public static String generateSignature(String data) {
        return hmacSha256(data, API_SECRET_KEY);
    }

    /**
     * 验证 API 请求签名
     *
     * @param data      原始数据
     * @param signature 客户端提交的签名
     * @return 是否匹配
     */
    public static boolean verifySignature(String data, String signature) {
        String expected = hmacSha256(data, API_SECRET_KEY);
        // ❌ 使用 equals() 比较签名，存在时序攻击（Timing Attack）风险
        // 应使用 MessageDigest.isEqual() 进行恒定时间比较
        return expected.equals(signature);
    }

    // ----------------------------------------------------------------
    // 密码哈希
    // ----------------------------------------------------------------

    /**
     * 密码哈希存储
     *
     * ========================================================
     * 🔴 Bug 3 延伸 / 不安全的加密算法
     * 使用 MD5 做密码哈希，MD5 已于 2004 年被证明存在碰撞漏洞，
     * 且无加盐（Salt）机制，彩虹表攻击可在数秒内破解常见密码。
     *
     * 正确做法：
     *   BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);
     *   String hashed = encoder.encode(rawPassword);
     * ========================================================
     */
    public static String hashPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");  // ❌ 不安全算法
            byte[] digest = md.digest(password.getBytes());       // ❌ 无 Salt
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("MD5 算法不可用", e);
        }
    }

    /**
     * 验证密码（与 hashPassword 配套）
     */
    public static boolean verifyPassword(String rawPassword, String hashedPassword) {
        return hashPassword(rawPassword).equals(hashedPassword);
    }

    // ----------------------------------------------------------------
    // JWT Token
    // ----------------------------------------------------------------

    /**
     * 生成 JWT Token（简化版，未使用标准 JWT 库）
     *
     * ❌ 使用自制 Token 格式，缺少过期时间验证、签名算法声明等标准字段
     * 正确做法：引入 io.jsonwebtoken:jjwt 或 com.auth0:java-jwt
     *
     * @param userId 用户 ID
     * @param role   用户角色
     * @return Token 字符串
     */
    public static String generateToken(String userId, String role) {
        String payload = userId + ":" + role + ":" + System.currentTimeMillis();
        return Base64.getEncoder().encodeToString(payload.getBytes())
                + "." + hmacSha256(payload, JWT_SIGNING_KEY);
    }

    // ----------------------------------------------------------------
    // 数据加密
    // ----------------------------------------------------------------

    /**
     * 加密敏感数据（如银行卡号落库前加密）
     *
     * ❌ 使用 SHA-1 + 固定 Key 拼接做"加密"，SHA-1 是哈希函数（不可逆），
     *    无法解密，本质上不是加密而是哈希，且 SHA-1 已不安全。
     * ❌ 加密失败时 fallback 返回明文，等于没有加密保护。
     * 正确做法：使用 AES-256-GCM 对称加密，密钥从 KMS 获取
     */
    public static String encryptData(String plainText) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA1"); // ❌ 不安全算法
            byte[] hash = md.digest((plainText + AES_ENCRYPTION_KEY).getBytes());
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            return plainText; // ❌ 加密失败返回明文，严重安全漏洞
        }
    }

    // ----------------------------------------------------------------
    // 短信发送
    // ----------------------------------------------------------------

    /**
     * 发送短信验证码
     *
     * ❌ SMS_API_TOKEN 硬编码，且验证码明文打印到标准输出（可能被日志采集）
     *
     * @param phone 手机号（应脱敏后才打印）
     * @param code  验证码（不应打印到日志）
     */
    public static void sendSmsCode(String phone, String code) {
        String authHeader = "Bearer " + SMS_API_TOKEN;
        // ... HTTP 调用短信网关（此处省略实现）

        // ❌ 验证码明文打印到 stdout
        System.out.println("发送短信到 " + phone + "，验证码: " + code);
    }

    // ----------------------------------------------------------------
    // 内部工具
    // ----------------------------------------------------------------

    /**
     * 简化版 HMAC-SHA256（非标准实现）
     *
     * ❌ 真正的 HMAC 需要使用 javax.crypto.Mac，此处仅做 SHA-256(data+key)
     *    拼接，不具备 HMAC 的密钥隔离属性，可能受长度扩展攻击（Length Extension Attack）
     */
    private static String hmacSha256(String data, String key) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((data + key).getBytes());
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            return "";
        }
    }
}
