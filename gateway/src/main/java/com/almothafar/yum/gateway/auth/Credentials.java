package com.almothafar.yum.gateway.auth;

// A username and its password: what a login sends, and what gateway.auth.users sets for each user. toString leaves the password out, so that nothing
// that prints one prints it.
record Credentials(String username, String password) {

    @Override
    public String toString() {
        return "Credentials[username=" + username + "]";
    }
}
