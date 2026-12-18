package com.roni.hisab;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.api.Scope;
import java.util.Collections;

/*
 * Google Drive sign-in for backups.
 *
 * Asks Google (through Google Play services on the phone) for permission to the
 * "drive.file" scope: the app can only see files it created itself, never the
 * rest of the user's Drive. Returns a short-lived access token; the web code
 * calls the Drive REST API with it.
 *
 * No client ID is needed in code. Google matches the app by its package name
 * and signing certificate (SHA-1), which must be registered once as an
 * "Android" OAuth client in Google Cloud Console.
 */
@CapacitorPlugin(name = "GDrive")
public class GDrivePlugin extends Plugin {
    private static final String SCOPE = "https://www.googleapis.com/auth/drive.file";
    private ActivityResultLauncher<IntentSenderRequest> launcher;
    private PluginCall pending;

    @Override
    public void load() {
        launcher = getActivity().registerForActivityResult(
            new ActivityResultContracts.StartIntentSenderForResult(),
            this::onConsentResult
        );
    }

    private AuthorizationRequest request() {
        return AuthorizationRequest.builder()
            .setRequestedScopes(Collections.singletonList(new Scope(SCOPE)))
            .build();
    }

    /** authorize({ interactive: boolean }) -> { accessToken } */
    @PluginMethod
    public void authorize(PluginCall call) {
        final boolean interactive = call.getBoolean("interactive", true);
        final Activity activity = getActivity();
        Identity.getAuthorizationClient(activity)
            .authorize(request())
            .addOnSuccessListener(result -> {
                if (!result.hasResolution()) {
                    resolveWith(call, result);
                    return;
                }
                if (!interactive) {
                    call.reject("Google sign-in needed", "NEED_CONSENT");
                    return;
                }
                PendingIntent pi = result.getPendingIntent();
                if (pi == null) {
                    call.reject("Google sign-in could not start", "NO_INTENT");
                    return;
                }
                if (pending != null) pending.reject("Replaced by a newer request", "BUSY");
                pending = call;
                call.setKeepAlive(true);
                try {
                    launcher.launch(new IntentSenderRequest.Builder(pi.getIntentSender()).build());
                } catch (Exception e) {
                    pending = null;
                    call.setKeepAlive(false);
                    call.reject("Google sign-in could not start: " + e.getMessage(), "NO_INTENT");
                }
            })
            .addOnFailureListener(e -> call.reject("Google sign-in failed: " + e.getMessage(), "AUTH_FAILED"));
    }

    private void onConsentResult(ActivityResult r) {
        PluginCall call = pending;
        pending = null;
        if (call == null) return;
        call.setKeepAlive(false);
        if (r.getResultCode() != Activity.RESULT_OK || r.getData() == null) {
            call.reject("Cancelled", "CANCELLED");
            return;
        }
        try {
            Intent data = r.getData();
            AuthorizationResult result = Identity.getAuthorizationClient(getActivity()).getAuthorizationResultFromIntent(data);
            resolveWith(call, result);
        } catch (Exception e) {
            call.reject("Google sign-in failed: " + e.getMessage(), "AUTH_FAILED");
        }
    }

    private void resolveWith(PluginCall call, AuthorizationResult result) {
        String token = result.getAccessToken();
        if (token == null || token.isEmpty()) {
            call.reject("Google did not return an access token", "NO_TOKEN");
            return;
        }
        JSObject ret = new JSObject();
        ret.put("accessToken", token);
        call.resolve(ret);
    }
}
