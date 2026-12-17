package com.example.umdisasteralert.logic;

public class AuthValidator {
    // 是否是 UM 邮箱
    public boolean isValidUmEmail(String email) {
        return email != null && email.matches("^[A-Za-z0-9._%+-]+@(siswa\\.)?um\\.edu\\.my$");
    }

    // 密码至少 8 位，要有字母和数字
    public boolean isValidPassword(String password) {
        return password != null && password.length() >= 8
                && password.matches(".*[A-Za-z].*") && password.matches(".*[0-9].*");
    }

    public String getEmailError(String email) {
        return isValidUmEmail(email) ? null : "Please use your UM email (@siswa.um.edu.my).";
    }

    public String getPasswordError(String password) {
        return isValidPassword(password) ? null : "Password must be 8+ characters with letters and numbers.";
    }
}
