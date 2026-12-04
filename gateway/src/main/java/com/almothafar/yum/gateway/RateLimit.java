package com.almothafar.yum.gateway;

// How many requests of a kind each client may make, a minute and a day.
public record RateLimit(long perMinute, long perDay) {
}
