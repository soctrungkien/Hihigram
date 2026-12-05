package tw.nekomimi.nekogram.settings;

import static org.telegram.messenger.LocaleController.getString;

import android.Manifest;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.View;

import androidx.biometric.BiometricManager;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Cells.TextDetailSettingsCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.PasscodeActivity;
import org.telegram.ui.SessionsActivity;
import org.telegram.ui.TwoStepVerificationActivity;

/** A local overview, not a remote account audit or a security score. */
public class HihigramSecurityActivity extends BaseNekoSettingsActivity {
    private static final int INFO = 0;
    private static final int PASSCODE = 1;
    private static final int DEVICE_LOCK = 2;
    private static final int BIOMETRICS = 3;
    private static final int NOTIFICATIONS = 4;
    private static final int PERMISSIONS = 5;
    private static final int REMOTE_INFO = 6;
    private static final int TWO_STEP = 7;
    private static final int SESSIONS = 8;
    private static final int FOOTER = 9;

    private final long ownerId;
    private String deviceLockStatus;
    private String biometricStatus;
    private String notificationsStatus;

    public HihigramSecurityActivity() {
        this(UserConfig.selectedAccount);
    }

    public HihigramSecurityActivity(int account) {
        super();
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            throw new IllegalArgumentException("Invalid account");
        }
        setCurrentAccount(account);
        ownerId = getUserConfig().getClientUserId();
    }

    private boolean isOwnerActive() {
        return !isFinished && ownerId != 0 && getUserConfig().isClientActivated()
                && getUserConfig().getClientUserId() == ownerId;
    }

    @Override
    public boolean onFragmentCreate() {
        return isOwnerActive() && super.onFragmentCreate();
    }

    @Override
    protected String getActionBarTitle() {
        return getString(R.string.HihigramSecurityTitle);
    }

    @Override
    protected void updateRows() {
        super.updateRows();
        rowCount = FOOTER + 1;
    }

    @Override
    public View createView(Context context) {
        refreshLocalStatus(context);
        return super.createView(context);
    }

    @Override
    public void onResume() {
        if (getParentActivity() != null) {
            refreshLocalStatus(getParentActivity());
        }
        super.onResume();
        if (!isOwnerActive()) {
            finishFragment();
        }
    }

    private void refreshLocalStatus(Context context) {
        try {
            KeyguardManager keyguard = (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
            boolean secure = keyguard != null && (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                    ? keyguard.isDeviceSecure() : keyguard.isKeyguardSecure());
            deviceLockStatus = getString(keyguard == null ? R.string.HihigramSecurityUnknown
                    : secure ? R.string.HihigramSecurityDeviceLockSet : R.string.HihigramSecurityDeviceLockNotSet);
        } catch (Exception e) {
            deviceLockStatus = getString(R.string.HihigramSecurityUnknown);
        }
        try {
            int result = BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG);
            switch (result) {
                case BiometricManager.BIOMETRIC_SUCCESS:
                    biometricStatus = getString(R.string.HihigramSecurityBiometricReady);
                    break;
                case BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED:
                    biometricStatus = getString(R.string.HihigramSecurityBiometricNotEnrolled);
                    break;
                case BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE:
                    biometricStatus = getString(R.string.HihigramSecurityBiometricNoHardware);
                    break;
                case BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE:
                    biometricStatus = getString(R.string.HihigramSecurityBiometricUnavailable);
                    break;
                default:
                    biometricStatus = getString(R.string.HihigramSecurityUnknown);
                    break;
            }
        } catch (Exception e) {
            biometricStatus = getString(R.string.HihigramSecurityUnknown);
        }
        try {
            boolean allowed = NotificationManagerCompat.from(context).areNotificationsEnabled();
            if (Build.VERSION.SDK_INT >= 33) {
                allowed &= ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
            }
            notificationsStatus = getString(allowed ? R.string.HihigramSecurityNotificationsAllowed
                    : R.string.HihigramSecurityNotificationsBlocked);
        } catch (Exception e) {
            notificationsStatus = getString(R.string.HihigramSecurityUnknown);
        }
    }

    private void openFragment(BaseFragment fragment) {
        if (isOwnerActive()) {
            fragment.setCurrentAccount(currentAccount);
            presentFragment(fragment);
        }
    }

    private Intent appSettingsIntent() {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getParentActivity().getPackageName()));
    }

    private void openSystemSettings(Intent intent) {
        if (getParentActivity() == null) {
            return;
        }
        try {
            getParentActivity().startActivity(intent);
        } catch (Exception e) {
            FileLog.e(e);
            try {
                getParentActivity().startActivity(appSettingsIntent());
            } catch (Exception fallbackError) {
                FileLog.e(fallbackError);
                showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                        .setTitle(getActionBarTitle())
                        .setMessage(getString(R.string.HihigramSecuritySettingsUnavailable))
                        .setPositiveButton(getString(R.string.OK), null).create());
            }
        }
    }

    @Override
    protected void onItemClick(View view, int position, float x, float y) {
        if (!isOwnerActive() || getParentActivity() == null) {
            return;
        }
        if (position == PASSCODE) {
            // Preserve the existing authentication gate before passcode management.
            openFragment(PasscodeActivity.determineOpenFragment());
        } else if (position == DEVICE_LOCK || position == BIOMETRICS) {
            openSystemSettings(new Intent(Settings.ACTION_SECURITY_SETTINGS));
        } else if (position == NOTIFICATIONS) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                openSystemSettings(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getParentActivity().getPackageName()));
            } else {
                openSystemSettings(appSettingsIntent());
            }
        } else if (position == PERMISSIONS) {
            openSystemSettings(appSettingsIntent());
        } else if (position == TWO_STEP) {
            openFragment(new TwoStepVerificationActivity(currentAccount));
        } else if (position == SESSIONS) {
            openFragment(new SessionsActivity(SessionsActivity.TYPE_DEVICES));
        }
    }

    @Override
    protected BaseListAdapter createAdapter(Context context) {
        return new ListAdapter(context);
    }

    private class ListAdapter extends BaseListAdapter {
        ListAdapter(Context context) {
            super(context);
        }

        @Override
        public int getItemViewType(int position) {
            return position == INFO || position == REMOTE_INFO || position == FOOTER ? TYPE_INFO_PRIVACY : TYPE_DETAIL_SETTINGS;
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position, boolean partial) {
            if (position == INFO || position == REMOTE_INFO || position == FOOTER) {
                int text = position == INFO ? R.string.HihigramSecurityInfo
                        : position == REMOTE_INFO ? R.string.HihigramSecurityRemoteInfo : R.string.HihigramSecurityFooter;
                ((TextInfoPrivacyCell) holder.itemView).setText(getString(text));
                return;
            }
            int title;
            String status;
            switch (position) {
                case PASSCODE:
                    title = R.string.HihigramSecurityAppPasscode;
                    status = getString(SharedConfig.passcodeHash.isEmpty()
                            ? R.string.HihigramSecurityPasscodeOff : R.string.HihigramSecurityPasscodeOn);
                    break;
                case DEVICE_LOCK:
                    title = R.string.HihigramSecurityDeviceLock;
                    status = deviceLockStatus;
                    break;
                case BIOMETRICS:
                    title = R.string.HihigramSecurityBiometrics;
                    status = biometricStatus;
                    break;
                case NOTIFICATIONS:
                    title = R.string.Notifications;
                    status = notificationsStatus;
                    break;
                case PERMISSIONS:
                    title = R.string.HihigramSecurityPermissions;
                    status = getString(R.string.HihigramSecurityPermissionsDetail);
                    break;
                case TWO_STEP:
                    title = R.string.TwoStepVerification;
                    status = getString(R.string.HihigramSecurityOpenTwoStep);
                    break;
                default:
                    title = R.string.SessionsTitle;
                    status = getString(R.string.HihigramSecurityOpenSessions);
                    break;
            }
            TextDetailSettingsCell cell = (TextDetailSettingsCell) holder.itemView;
            cell.setMultilineDetail(true);
            cell.setTextAndValue(getString(title), status, position != PERMISSIONS && position != SESSIONS);
        }
    }
}
