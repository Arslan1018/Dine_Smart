package com.arslan.dinesmart.util;

import android.app.Activity;
import android.content.Intent;

import com.arslan.dinesmart.view.CustomerHomeActivity;
import com.arslan.dinesmart.view.OwnerHomeActivity;
import com.arslan.dinesmart.view.StaffHomeActivity;

public class RoleRouter {

    public static void go(Activity from, String role) {
        if (from == null) return;

        Class<?> targetClass;
        if (role != null && role.equalsIgnoreCase("owner")) {
            targetClass = OwnerHomeActivity.class;
        } else if (role != null && role.equalsIgnoreCase("staff")) {
            targetClass = StaffHomeActivity.class;
        } else {
            targetClass = CustomerHomeActivity.class;
        }

        Intent intent = new Intent(from, targetClass);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        from.startActivity(intent);
        from.finish();
    }
}