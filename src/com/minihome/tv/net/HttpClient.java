package com.minihome.tv.net;

/**
 * Узкий контракт HTTP-транспорта для источников данных (принцип D).
 */
public interface HttpClient {
    String get(String url) throws Exception;
}
