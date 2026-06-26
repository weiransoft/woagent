package com.weiransoft.woagent.common.models;

import java.io.Serializable;

/**
 * 基础响应模型
 */
public class Response<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private String code;
    private String message;
    private T data;

    /**
     * 构造方法
     */
    public Response() {
    }

    /**
     * 构造方法
     * @param code 响应码
     * @param message 响应消息
     * @param data 响应数据
     */
    public Response(String code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    /**
     * 成功响应
     * @param data 响应数据
     * @param <T> 数据类型
     * @return 响应
     */
    public static <T> Response<T> success(T data) {
        return new Response<>("200", "success", data);
    }

    /**
     * 成功响应
     * @param <T> 数据类型
     * @return 响应
     */
    public static <T> Response<T> success() {
        return new Response<>("200", "success", null);
    }

    /**
     * 失败响应
     * @param code 响应码
     * @param message 响应消息
     * @param <T> 数据类型
     * @return 响应
     */
    public static <T> Response<T> error(String code, String message) {
        return new Response<>(code, message, null);
    }

    /**
     * 失败响应（整数错误码）
     * @param code 响应码
     * @param message 响应消息
     * @param <T> 数据类型
     * @return 响应
     */
    public static <T> Response<T> error(int code, String message) {
        return new Response<>(String.valueOf(code), message, null);
    }

    /**
     * 失败响应（整数错误码，带数据）
     * @param code 响应码
     * @param message 响应消息
     * @param data 响应数据
     * @param <T> 数据类型
     * @return 响应
     */
    public static <T> Response<T> error(int code, String message, T data) {
        return new Response<>(String.valueOf(code), message, data);
    }

    /**
     * 成功响应（带消息）
     * @param data 响应数据
     * @param message 响应消息
     * @param <T> 数据类型
     * @return 响应
     */
    public static <T> Response<T> success(T data, String message) {
        return new Response<>("200", message, data);
    }

    /**
     * 失败响应
     * @param message 响应消息
     * @param <T> 数据类型
     * @return 响应
     */
    public static <T> Response<T> error(String message) {
        return new Response<>("500", message, null);
    }

    /**
     * 判断是否成功
     * @return 是否成功
     */
    public boolean isSuccess() {
        return "200".equals(code);
    }

    /**
     * 获取响应码
     * @return 响应码
     */
    public String getCode() {
        return code;
    }

    /**
     * 设置响应码
     * @param code 响应码
     */
    public void setCode(String code) {
        this.code = code;
    }

    /**
     * 获取响应消息
     * @return 响应消息
     */
    public String getMessage() {
        return message;
    }

    /**
     * 设置响应消息
     * @param message 响应消息
     */
    public void setMessage(String message) {
        this.message = message;
    }

    /**
     * 获取响应数据
     * @return 响应数据
     */
    public T getData() {
        return data;
    }

    /**
     * 设置响应数据
     * @param data 响应数据
     */
    public void setData(T data) {
        this.data = data;
    }
}