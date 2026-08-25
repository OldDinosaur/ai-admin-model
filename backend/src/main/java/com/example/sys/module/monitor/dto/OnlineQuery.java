package com.example.sys.module.monitor.dto;

/** 在线用户查询条件（可选按用户名/IP 关键字过滤，required=false 语义等价于 keyword 可为 null）。 */
public record OnlineQuery(String keyword) {
}
