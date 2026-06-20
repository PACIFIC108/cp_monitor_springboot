package com.cpsubmission.monitor.security;

import com.cpsubmission.monitor.model.User;
import java.util.Map;

public class UserPrincipal {
    private final User user;
    private final Map<String, Object> codeforcesUser;

    public UserPrincipal(User user, Map<String, Object> codeforcesUser) {
        this.user = user;
        this.codeforcesUser = codeforcesUser;
    }

    public User getUser() {
        return user;
    }

    public Map<String, Object> getCodeforcesUser() {
        return codeforcesUser;
    }
}
