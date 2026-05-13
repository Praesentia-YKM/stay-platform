package com.stay.config.redis;

public record RedisNodeInfo(
        String host,
        int port
) { }
