package com.ricecall.app;

import com.ricecall.app.model.SessionStore;

/**
 * Endpoints taken directly from https://app.ricecall.com and
 * https://github.com/NerdyHomeReOpen/RiceCall (.env.example, src/utils/env.ts).
 */
public final class Config {
    public static final String CLIENT_VERSION = "0.5.3";
    public static final String DEFAULT_REGION = "tw";

    // Production endpoints (app.ricecall.com)
    public static final String PROD_API_URL = "https://api.ricecall.com";
    public static final String PROD_WS_URL = "https://api.ricecall.com";
    public static final String PROD_DOCS_URL = "https://docs.ricecall.com";
    public static final String PROD_WEB_URL = "https://ricecall.com";
    public static final String PROD_SHOW_URL = "https://show.ricecall.com";

    // Dev endpoints
    public static final String DEV_API_URL = "https://api-dev.ricecall.com";
    public static final String DEV_WS_URL = "https://api-dev.ricecall.com";
    public static final String DEV_DOCS_URL = "https://docs-dev.ricecall.com";
    public static final String DEV_WEB_URL = "https://dev.ricecall.com";
    public static final String DEV_SHOW_URL = "https://show-dev.ricecall.com";

    private Config() {}

    public static String apiUrl(SessionStore session) {
        return session.isDevEnv() ? DEV_API_URL : PROD_API_URL;
    }

    public static String wsUrl(SessionStore session) {
        return session.isDevEnv() ? DEV_WS_URL : PROD_WS_URL;
    }

    public static String docsUrl(SessionStore session) {
        return session.isDevEnv() ? DEV_DOCS_URL : PROD_DOCS_URL;
    }

    public static String webUrl(SessionStore session) {
        return session.isDevEnv() ? DEV_WEB_URL : PROD_WEB_URL;
    }

    public static String showUrl(SessionStore session) {
        return session.isDevEnv() ? DEV_SHOW_URL : PROD_SHOW_URL;
    }
}
