package com.novera.konooz_al_islam;

import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.novera.konooz_al_islam.databinding.ActivityMainBinding;
import com.novera.konooz_al_islam.ui.contact.ContactUsFragment;
import com.novera.konooz_al_islam.ui.database.StoryRepository;
import com.novera.konooz_al_islam.ui.imams.ImamsStoriesFragment;
import com.novera.konooz_al_islam.ui.info.InfoFragment;
import com.novera.konooz_al_islam.ui.olama.OlamaStoriesFragment;
import com.novera.konooz_al_islam.ui.prophet.ProphetStoriesFragment;
import com.novera.konooz_al_islam.ui.sahaba.SahabaStoriesFragment;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;

public class MainActivity extends AppCompatActivity {

    private static final String AUTH_TAG = "Auth";
    private static final String EXTRA_BACKSTACK_NAME = "extra_overlay";

    private ActivityMainBinding binding;
    private final Map<Integer, String> navHostFragmentTags = new HashMap<>();
    private final Map<Integer, NavHostFragment> navHostFragments = new HashMap<>();
    private final Set<Integer> attachedListenerTabs = new HashSet<>();
    private int currentItemId = 0;
    private NavController currentNavController;
    private String activeSessionKey = null;

    private ImageView customBackArrow;
    private MaterialToolbar toolbar;

    private View authOverlay;
    private MaterialButton btnGoogleSignIn;
    private MaterialButton btnGuestSignIn;
    private ProgressBar authProgressBar;
    private TextView authErrorText;
    private TextView savedAccountHint;
    private boolean returningToGuestOnCancel = false;

    private CredentialManager credentialManager;
    private FirebaseAuth firebaseAuth;
    private FirebaseAuth.AuthStateListener authStateListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        toolbar = findViewById(R.id.custom_toolbar);
        setSupportActionBar(toolbar);

        customBackArrow = findViewById(R.id.custom_back_arrow);
        customBackArrow.setOnClickListener(v -> onSupportNavigateUp());

        authOverlay = findViewById(R.id.authOverlay);
        btnGoogleSignIn = findViewById(R.id.btnGoogleSignIn);
        btnGuestSignIn = findViewById(R.id.btnGuestSignIn);
        authProgressBar = findViewById(R.id.authProgressBar);
        authErrorText = findViewById(R.id.authErrorText);
        savedAccountHint = findViewById(R.id.savedAccountHint);

        navHostFragmentTags.put(R.id.navigation_prophet, "nav_host_prophet");
        navHostFragmentTags.put(R.id.navigation_imams, "nav_host_imams");
        navHostFragmentTags.put(R.id.navigation_sahaba, "nav_host_sahaba");
        navHostFragmentTags.put(R.id.navigation_olama, "nav_host_olama");

        if (toolbar.getOverflowIcon() != null) {
            toolbar.getOverflowIcon().setTint(ContextCompat.getColor(this, R.color.purple_700));
        }

        if (savedInstanceState != null) {
            currentItemId = savedInstanceState.getInt("currentItemId", R.id.navigation_prophet);
            if (!navHostFragmentTags.containsKey(currentItemId)) {
                currentItemId = R.id.navigation_prophet;
            }
        } else {
            currentItemId = R.id.navigation_prophet;
        }

        credentialManager = CredentialManager.create(this);
        firebaseAuth = FirebaseAuth.getInstance();

        btnGoogleSignIn.setOnClickListener(v -> onGoogleSignInClicked());
        btnGuestSignIn.setOnClickListener(v -> enterGuestMode());

        setupBackStackAndNavigation();

        authStateListener = auth -> handleAuthStateChange(auth.getCurrentUser());
        firebaseAuth.addAuthStateListener(authStateListener);

        if (firebaseAuth.getCurrentUser() != null) {
            handleAuthStateChange(firebaseAuth.getCurrentUser());
        } else if (StoryRepository.isGuestMode(this)) {
            enterGuestMode();
        } else {
            showAuthOverlay();
            attemptAutoSignIn();
        }
    }

    private boolean isSessionActive() {
        return firebaseAuth.getCurrentUser() != null || StoryRepository.isGuestMode(this);
    }

    private void setupBackStackAndNavigation() {
        getSupportFragmentManager().addOnBackStackChangedListener(this::syncNavigationChrome);

        binding.navView.setOnItemSelectedListener(item -> {
            if (!isSessionActive()) return false;
            int itemId = item.getItemId();
            if (currentItemId == itemId && navHostFragments.containsKey(itemId)) {
                NavHostFragment navHostFragment = navHostFragments.get(itemId);
                if (navHostFragment != null) {
                    NavController navController = navHostFragment.getNavController();
                    navController.popBackStack(navController.getGraph().getStartDestinationId(), false);
                }
                syncNavigationChrome();
                return true;
            } else {
                switchToNavHostFragment(itemId);
                return true;
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (closeExtraOverlayIfOpen()) {
                    return;
                }
                if (currentNavController != null && currentNavController.popBackStack()) {
                    return;
                }
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
            }
        });
    }

    private boolean closeExtraOverlayIfOpen() {
        FragmentManager fm = getSupportFragmentManager();
        Fragment contactFragment = fm.findFragmentByTag("extra_contact");
        Fragment aboutFragment = fm.findFragmentByTag("extra_about");
        if ((contactFragment != null && contactFragment.isVisible()) ||
                (aboutFragment != null && aboutFragment.isVisible())) {
            fm.popBackStackImmediate(EXTRA_BACKSTACK_NAME, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            Fragment mainNavHost = fm.findFragmentByTag(navHostFragmentTags.get(currentItemId));
            if (mainNavHost != null && !fm.isStateSaved()) {
                fm.beginTransaction().show(mainNavHost).commitNowAllowingStateLoss();
            }
            syncNavigationChrome();
            return true;
        }
        return false;
    }

    private void syncNavigationChrome() {
        if (isFinishing() || isDestroyed()) return;
        FragmentManager fm = getSupportFragmentManager();
        Fragment contactFragment = fm.findFragmentByTag("extra_contact");
        Fragment aboutFragment = fm.findFragmentByTag("extra_about");

        if (contactFragment != null && contactFragment.isVisible()) {
            binding.navView.setVisibility(View.GONE);
            customBackArrow.setVisibility(View.VISIBLE);
            updateToolbar(R.id.action_contact_us);
            invalidateOptionsMenu();
            return;
        }
        if (aboutFragment != null && aboutFragment.isVisible()) {
            binding.navView.setVisibility(View.GONE);
            customBackArrow.setVisibility(View.VISIBLE);
            updateToolbar(R.id.action_about);
            invalidateOptionsMenu();
            return;
        }

        if (!isSessionActive() || authOverlay.getVisibility() == View.VISIBLE) {
            return;
        }

        binding.navView.setVisibility(View.VISIBLE);
        Fragment mainNavHost = fm.findFragmentByTag(navHostFragmentTags.get(currentItemId));
        if (mainNavHost != null && !mainNavHost.isVisible() && !fm.isStateSaved()) {
            fm.beginTransaction().show(mainNavHost).commitNowAllowingStateLoss();
        }

        boolean isAtStart = true;
        if (currentNavController != null && currentNavController.getCurrentDestination() != null) {
            isAtStart = currentNavController.getCurrentDestination().getId()
                    == currentNavController.getGraph().getStartDestinationId();
        }
        customBackArrow.setVisibility(isAtStart ? View.GONE : View.VISIBLE);
        updateToolbar(currentItemId);
        invalidateOptionsMenu();
    }

    private void enterGuestMode() {
        if (isFinishing() || isDestroyed()) return;
        StoryRepository.setGuestMode(this, true);
        if (!StoryRepository.GUEST_LOCAL_UID.equals(activeSessionKey)) {
            if (activeSessionKey != null) {
                clearNavHostFragments();
            }
            activeSessionKey = StoryRepository.GUEST_LOCAL_UID;
            hideAuthOverlay();
            binding.navView.setSelectedItemId(currentItemId);
            switchToNavHostFragment(currentItemId);
            invalidateOptionsMenu();
        } else {
            hideAuthOverlay();
            syncNavigationChrome();
        }
    }

    private void handleAuthStateChange(FirebaseUser user) {
        if (isFinishing() || isDestroyed()) return;

        if (user == null) {
            if (StoryRepository.isGuestMode(this)) {
                enterGuestMode();
                return;
            }
            activeSessionKey = null;
            clearNavHostFragments();
            showAuthOverlay();
            invalidateOptionsMenu();
            return;
        }

        returningToGuestOnCancel = false;
        StoryRepository.setGuestMode(this, false);
        StoryRepository.saveSignedInEmail(this, user.getEmail());
        String uid = user.getUid();
        if (!uid.equals(activeSessionKey)) {
            if (activeSessionKey != null) {
                clearNavHostFragments();
            }
            activeSessionKey = uid;
            hideAuthOverlay();
            binding.navView.setSelectedItemId(currentItemId);
            switchToNavHostFragment(currentItemId);
            invalidateOptionsMenu();
        }
    }

    private void showAuthOverlay() {
        authOverlay.setVisibility(View.VISIBLE);
        authProgressBar.setVisibility(View.GONE);
        authErrorText.setVisibility(View.GONE);
        btnGoogleSignIn.setEnabled(true);
        String savedEmail = StoryRepository.getSavedSignedInEmail(this);
        if (savedEmail != null && !savedEmail.isEmpty()) {
            savedAccountHint.setText(getString(R.string.saved_account_hint_format, savedEmail));
            savedAccountHint.setVisibility(View.VISIBLE);
        } else {
            savedAccountHint.setVisibility(View.GONE);
        }
        binding.navView.setVisibility(View.GONE);
        binding.navHostContainer.setVisibility(View.GONE);
        customBackArrow.setVisibility(View.GONE);
        updateToolbar(0);
        invalidateOptionsMenu();
    }

    private void hideAuthOverlay() {
        authOverlay.setVisibility(View.GONE);
        authProgressBar.setVisibility(View.GONE);
        authErrorText.setVisibility(View.GONE);
        btnGoogleSignIn.setEnabled(true);
        binding.navView.setVisibility(View.VISIBLE);
        binding.navHostContainer.setVisibility(View.VISIBLE);
    }

    private void clearNavHostFragments() {
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction ft = fm.beginTransaction();
        boolean hasChanges = false;
        for (String tag : navHostFragmentTags.values()) {
            Fragment f = fm.findFragmentByTag(tag);
            if (f != null) {
                ft.remove(f);
                hasChanges = true;
            }
        }
        Fragment extraAbout = fm.findFragmentByTag("extra_about");
        if (extraAbout != null) {
            ft.remove(extraAbout);
            hasChanges = true;
        }
        Fragment extraContact = fm.findFragmentByTag("extra_contact");
        if (extraContact != null) {
            ft.remove(extraContact);
            hasChanges = true;
        }
        if (hasChanges && !fm.isStateSaved()) {
            ft.commitNowAllowingStateLoss();
        }
        navHostFragments.clear();
        attachedListenerTabs.clear();
        currentNavController = null;
    }

    private void attemptAutoSignIn() {
        if (firebaseAuth.getCurrentUser() != null || StoryRepository.isGuestMode(this)) return;
        String clientId;
        try {
            clientId = getString(R.string.default_web_client_id);
        } catch (Exception e) {
            return;
        }

        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build();

        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();

        Executor executor = ContextCompat.getMainExecutor(this);
        credentialManager.getCredentialAsync(this, request, null, executor,
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse response) {
                        signInWithGoogleCredential(response.getCredential(), true);
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                    }
                });
    }

    private void onGoogleSignInClicked() {
        String clientId;
        try {
            clientId = getString(R.string.default_web_client_id);
        } catch (Exception e) {
            authErrorText.setText("إعدادات تسجيل الدخول غير مكتملة");
            authErrorText.setVisibility(View.VISIBLE);
            return;
        }

        btnGoogleSignIn.setEnabled(false);
        authProgressBar.setVisibility(View.VISIBLE);
        authErrorText.setVisibility(View.GONE);

        GetSignInWithGoogleOption signInOption = new GetSignInWithGoogleOption.Builder(clientId).build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build();

        Executor executor = ContextCompat.getMainExecutor(this);
        credentialManager.getCredentialAsync(this, request, null, executor,
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse response) {
                        signInWithGoogleCredential(response.getCredential(), false);
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        btnGoogleSignIn.setEnabled(true);
                        authProgressBar.setVisibility(View.GONE);
                        if (e instanceof GetCredentialCancellationException) {
                            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: " + e.getMessage(), e);
                            if (returningToGuestOnCancel && StoryRepository.isGuestMode(MainActivity.this)) {
                                returningToGuestOnCancel = false;
                                hideAuthOverlay();
                                syncNavigationChrome();
                            }
                        } else {
                            Log.e(AUTH_TAG, "Google Sign-In failed", e);
                            authErrorText.setText(e.getLocalizedMessage() != null
                                    ? e.getLocalizedMessage()
                                    : "تعذر تسجيل الدخول بحساب Google");
                            authErrorText.setVisibility(View.VISIBLE);
                        }
                    }
                });
    }

    private void signInWithGoogleCredential(Credential credential, boolean silent) {
        if (credential instanceof CustomCredential &&
                GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            try {
                GoogleIdTokenCredential googleCred = GoogleIdTokenCredential.createFrom(credential.getData());
                firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(googleCred.getIdToken(), null))
                        .addOnFailureListener(e -> {
                            Log.e(AUTH_TAG, "Firebase signInWithCredential failed", e);
                            if (!silent) {
                                btnGoogleSignIn.setEnabled(true);
                                authProgressBar.setVisibility(View.GONE);
                                authErrorText.setText("تعذر إكمال تسجيل الدخول");
                                authErrorText.setVisibility(View.VISIBLE);
                            }
                        });
            } catch (Exception e) {
                Log.e(AUTH_TAG, "Failed to parse GoogleIdTokenCredential", e);
                if (!silent) {
                    btnGoogleSignIn.setEnabled(true);
                    authProgressBar.setVisibility(View.GONE);
                }
            }
        } else if (!silent) {
            btnGoogleSignIn.setEnabled(true);
            authProgressBar.setVisibility(View.GONE);
            authErrorText.setText("نوع بيانات اعتماد غير مدعوم");
            authErrorText.setVisibility(View.VISIBLE);
        }
    }

    private void signOut() {
        StoryRepository.resetSessionSyncFlag();
        StoryRepository.setGuestMode(this, false);
        StoryRepository.clearSavedSignedInEmail(this);
        Executor executor = ContextCompat.getMainExecutor(this);
        credentialManager.clearCredentialStateAsync(
                new ClearCredentialStateRequest(),
                null,
                executor,
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override
                    public void onResult(Void unused) {
                        firebaseAuth.signOut();
                    }

                    @Override
                    public void onError(@NonNull ClearCredentialException e) {
                        Log.w(AUTH_TAG, "Failed to clear credential state: " + e.getMessage());
                        firebaseAuth.signOut();
                    }
                });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        if (!isSessionActive() ||
                authOverlay.getVisibility() == View.VISIBLE ||
                currentNavController == null ||
                currentNavController.getCurrentDestination() == null) {
            return false;
        }
        int destId = currentNavController.getCurrentDestination().getId();

        if (destId == R.id.navigation_prophet ||
                destId == R.id.navigation_imams ||
                destId == R.id.navigation_sahaba ||
                destId == R.id.navigation_olama) {
            getMenuInflater().inflate(R.menu.main_menu, menu);
            FirebaseUser currentUser = firebaseAuth.getCurrentUser();
            boolean isGoogleSignedIn = currentUser != null;
            MenuItem accountStatusItem = menu.findItem(R.id.action_account_status);
            MenuItem syncItem = menu.findItem(R.id.action_sync);
            MenuItem signInItem = menu.findItem(R.id.action_sign_in_google);
            MenuItem signOutItem = menu.findItem(R.id.action_sign_out);
            if (accountStatusItem != null) {
                if (isGoogleSignedIn) {
                    String email = currentUser.getEmail();
                    if (email == null || email.isEmpty()) {
                        email = StoryRepository.getSavedSignedInEmail(this);
                    }
                    accountStatusItem.setTitle(email != null && !email.isEmpty()
                            ? getString(R.string.account_signed_in_format, email)
                            : "تم تسجيل الدخول بحساب Google");
                } else {
                    accountStatusItem.setTitle(getString(R.string.account_guest_label));
                }
            }
            if (syncItem != null) syncItem.setVisible(isGoogleSignedIn);
            if (signInItem != null) signInItem.setVisible(!isGoogleSignedIn);
            if (signOutItem != null) signOutItem.setVisible(isGoogleSignedIn);
            return true;
        }
        return false;
    }

    private void switchToNavHostFragment(int itemId) {
        if (!isSessionActive()) return;
        String tag = navHostFragmentTags.get(itemId);
        if (tag == null) return;

        FragmentManager fm = getSupportFragmentManager();
        if (fm.isStateSaved()) return;

        FragmentTransaction ft = fm.beginTransaction();

        for (Map.Entry<Integer, String> entry : navHostFragmentTags.entrySet()) {
            if (entry.getKey() != itemId) {
                Fragment other = fm.findFragmentByTag(entry.getValue());
                if (other != null) {
                    ft.hide(other);
                }
            }
        }

        NavHostFragment navHostFragment = (NavHostFragment) fm.findFragmentByTag(tag);
        if (navHostFragment == null) {
            navHostFragment = createNavHostFragment(itemId);
            ft.add(R.id.nav_host_container, navHostFragment, tag);
        } else {
            ft.show(navHostFragment);
        }

        ft.commitNow();

        currentItemId = itemId;
        currentNavController = navHostFragment.getNavController();
        navHostFragments.put(itemId, navHostFragment);

        if (!attachedListenerTabs.contains(itemId)) {
            attachedListenerTabs.add(itemId);
            currentNavController.addOnDestinationChangedListener((controller, destination, arguments) -> {
                if (controller != currentNavController) return;
                if (getSupportActionBar() != null) {
                    getSupportActionBar().setDisplayHomeAsUpEnabled(false);
                    getSupportActionBar().setHomeButtonEnabled(false);
                }
                toolbar.setNavigationIcon(null);
                boolean isStart = destination.getId() == controller.getGraph().getStartDestinationId();
                customBackArrow.setVisibility(isStart ? View.GONE : View.VISIBLE);
                invalidateOptionsMenu();
            });
        }

        syncNavigationChrome();
    }

    private NavHostFragment createNavHostFragment(int itemId) {
        int navGraphId;

        if (itemId == R.id.navigation_prophet) {
            navGraphId = R.navigation.nav_prophets;
        } else if (itemId == R.id.navigation_imams) {
            navGraphId = R.navigation.nav_imams;
        } else if (itemId == R.id.navigation_sahaba) {
            navGraphId = R.navigation.nav_sahaba;
        } else if (itemId == R.id.navigation_olama) {
            navGraphId = R.navigation.nav_olama;
        } else {
            throw new IllegalArgumentException("Unknown navigation item id");
        }

        return NavHostFragment.create(navGraphId);
    }

    private void updateToolbar(int itemId) {
        ImageView toolbarLogo = findViewById(R.id.toolbar_logo);
        TextView toolbarTitle = findViewById(R.id.toolbar_title);

        if (itemId == R.id.navigation_prophet) {
            toolbarLogo.setImageResource(R.mipmap.ic_prophets);
            toolbarTitle.setText("قصص الأنبياء");
        } else if (itemId == R.id.navigation_imams) {
            toolbarLogo.setImageResource(R.mipmap.ic_imams);
            toolbarTitle.setText("قصص الأئمة والمعصومين");
        } else if (itemId == R.id.navigation_sahaba) {
            toolbarLogo.setImageResource(R.mipmap.ic_sahaba);
            toolbarTitle.setText("قصص الصحابة والتابعين");
        } else if (itemId == R.id.navigation_olama) {
            toolbarLogo.setImageResource(R.mipmap.ic_olama);
            toolbarTitle.setText("قصص العلماء");
        } else if (itemId == R.id.action_contact_us) {
            toolbarLogo.setImageResource(R.mipmap.ic_logo);
            toolbarTitle.setText("اتصل بنا");
        } else if (itemId == R.id.action_about) {
            toolbarLogo.setImageResource(R.mipmap.ic_logo);
            toolbarTitle.setText("عن التطبيق");
        } else {
            toolbarLogo.setImageResource(R.mipmap.ic_logo);
            toolbarTitle.setText(getString(R.string.app_name));
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        if (closeExtraOverlayIfOpen()) {
            return true;
        }
        return (currentNavController != null && currentNavController.navigateUp())
                || super.onSupportNavigateUp();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("currentItemId", currentItemId);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) {
            return true;
        }
        if (id == R.id.action_sign_in_google) {
            returningToGuestOnCancel = StoryRepository.isGuestMode(this);
            showAuthOverlay();
            onGoogleSignInClicked();
            return true;
        }
        if (id == R.id.action_sign_out) {
            signOut();
            return true;
        }
        if (id == R.id.action_sync) {
            Toast.makeText(this, "جاري التحقق من تحديثات قاعدة البيانات...", Toast.LENGTH_SHORT).show();
            new StoryRepository(this).forceCheckForUpdates((updated, msg) -> {
                if (isFinishing() || isDestroyed()) return;
                if (updated) {
                    reloadVisibleTabFragment();
                }
                if (msg != null && !msg.isEmpty()) {
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                }
            });
            return true;
        }

        String extraTag = null;
        if (id == R.id.action_about) {
            extraTag = "extra_about";
        } else if (id == R.id.action_contact_us) {
            extraTag = "extra_contact";
        }
        if (extraTag == null) return super.onOptionsItemSelected(item);

        FragmentManager fm = getSupportFragmentManager();
        if (fm.isStateSaved()) return true;

        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStackImmediate(EXTRA_BACKSTACK_NAME, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }

        FragmentTransaction ft = fm.beginTransaction();
        binding.navView.setVisibility(View.GONE);

        Fragment mainNavHost = fm.findFragmentByTag(navHostFragmentTags.get(currentItemId));
        if (mainNavHost != null) ft.hide(mainNavHost);

        Fragment newFragment = extraTag.equals("extra_about")
                ? new InfoFragment()
                : new ContactUsFragment();
        ft.add(R.id.nav_host_container, newFragment, extraTag);
        ft.addToBackStack(EXTRA_BACKSTACK_NAME);
        ft.commit();

        customBackArrow.setVisibility(View.VISIBLE);
        updateToolbar(id);
        return true;
    }

    private void reloadVisibleTabFragment() {
        NavHostFragment host = navHostFragments.get(currentItemId);
        if (host == null) return;
        for (Fragment child : host.getChildFragmentManager().getFragments()) {
            if (child instanceof ProphetStoriesFragment) {
                ((ProphetStoriesFragment) child).reloadFromLocalCache();
            } else if (child instanceof ImamsStoriesFragment) {
                ((ImamsStoriesFragment) child).reloadFromLocalCache();
            } else if (child instanceof SahabaStoriesFragment) {
                ((SahabaStoriesFragment) child).reloadFromLocalCache();
            } else if (child instanceof OlamaStoriesFragment) {
                ((OlamaStoriesFragment) child).reloadFromLocalCache();
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (firebaseAuth != null && authStateListener != null) {
            firebaseAuth.removeAuthStateListener(authStateListener);
        }
        super.onDestroy();
    }
}
