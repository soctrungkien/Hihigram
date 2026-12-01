package tw.nekomimi.nekogram.passkey;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.CameraScanActivity;

public class LoginQrScanner {

    private static final int TYPE_UNKNOWN = -1;
    private static final int TYPE_PASSKEY = 0;

    private static int getLinkType(String link) {
        if (link.startsWith("tg://passkey?")) {
            return TYPE_PASSKEY;
        } else {
            return TYPE_UNKNOWN;
        }
    }

    public static void showScanner(BaseFragment fragment, Utilities.Callback2<TLRPC.auth_Authorization, String> done) {
        CameraScanActivity.showAsSheet(fragment, true, CameraScanActivity.TYPE_QR, new CameraScanActivity.CameraScanActivityDelegate() {
            @Override
            public void didFindQr(String link) {
                var type = getLinkType(link);
                if (type == TYPE_PASSKEY) {
                    try {
                        var passkey = PasskeyQr.decodePasskeyUrl(link);
                        DecryptQrSheet.show(fragment.getParentActivity(), passkey,
                                LocaleController.getString(R.string.PassQR),
                                () -> PasskeyQr.login(fragment.getParentActivity(),
                                        fragment.getCurrentAccount(), passkey, done));
                    } catch (Exception e) {
                        FileLog.e(e);
                        done.run(null, LocaleController.getString(R.string.InvalidPassQr));
                    }
                }
            }

            @Override
            public boolean validateQr(String link) {
                return getLinkType(link) != TYPE_UNKNOWN;
            }
        });
    }
}
