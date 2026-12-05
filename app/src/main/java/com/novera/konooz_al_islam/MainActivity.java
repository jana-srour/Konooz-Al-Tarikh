package com.novera.konooz_al_islam;

import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.novera.konooz_al_islam.databinding.ActivityMainBinding;
import com.novera.konooz_al_islam.ui.contact.ContactUsFragment;
import com.novera.konooz_al_islam.ui.database.StoryDatabaseHelper;
import com.novera.konooz_al_islam.ui.info.InfoFragment;
import com.google.android.material.appbar.MaterialToolbar;

import java.util.HashMap;
import java.util.Map;
import android.util.Log;


public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private final Map<Integer, String> navHostFragmentTags = new HashMap<>();
    private final Map<Integer, NavHostFragment> navHostFragments = new HashMap<>();
    private int currentItemId = 0;
    private NavController currentNavController;
    private NavController newnavController;

    private ImageView customBackArrow;
    private MaterialToolbar toolbar;


    @Override
    protected void onCreate(Bundle savedInstanceState) {

        Thread.setDefaultUncaughtExceptionHandler((thread, e) -> {
            Log.e("CRASH", "Uncaught exception: ", e);
        });

        super.onCreate(savedInstanceState);

        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        toolbar = findViewById(R.id.custom_toolbar);
        setSupportActionBar(toolbar);

        // Find the custom back arrow ImageView
        customBackArrow = findViewById(R.id.custom_back_arrow);

        // Set click listener for custom back arrow
        customBackArrow.setOnClickListener(v -> onSupportNavigateUp());

        // Define tags for NavHostFragments
        navHostFragmentTags.put(R.id.navigation_prophet, "nav_host_prophet");
        navHostFragmentTags.put(R.id.navigation_imams, "nav_host_imams");
        navHostFragmentTags.put(R.id.navigation_sahaba, "nav_host_sahaba");
        navHostFragmentTags.put(R.id.navigation_olama, "nav_host_olama");

        // Set custom color for the 3 dots
        if (toolbar.getOverflowIcon() != null) {
            toolbar.getOverflowIcon().setTint(getResources().getColor(R.color.purple_700, null));
        }

        getSupportFragmentManager().addOnBackStackChangedListener(() -> {
            FragmentManager fm = getSupportFragmentManager();

            // Check if an extra fragment is visible
            Fragment contactFragment = fm.findFragmentByTag("extra_contact");
            Fragment aboutFragment = fm.findFragmentByTag("extra_about");

            if ((contactFragment != null && contactFragment.isVisible()) ||
                    (aboutFragment != null && aboutFragment.isVisible())) {
                binding.navView.setVisibility(View.GONE); // hide bottom nav
                customBackArrow.setVisibility(View.VISIBLE); // show back arrow on extra fragments
            } else {
                binding.navView.setVisibility(View.VISIBLE); // show bottom nav
                // Show or hide back arrow based on current NavHostFragment destination
                Fragment mainNavHost = fm.findFragmentByTag(navHostFragmentTags.get(currentItemId));
                if (mainNavHost != null) {
                    NavController navController = ((NavHostFragment) mainNavHost).getNavController();
                    if (navController.getCurrentDestination() != null &&
                            navController.getCurrentDestination().getId() == navController.getGraph().getStartDestinationId()) {
                        customBackArrow.setVisibility(View.GONE); // hide on home
                    } else {
                        customBackArrow.setVisibility(View.VISIBLE); // show on chapters/story
                    }
                }
            }

            if (contactFragment != null && contactFragment.isVisible()) {
                updateToolbar(R.id.action_contact_us);
            } else if (aboutFragment != null && aboutFragment.isVisible()) {
                updateToolbar(R.id.action_about);
            } else {
                // No extra fragment visible → show toolbar for current main tab
                updateToolbar(currentItemId);
            }

            // Show main NavHost if no extra fragment
            Fragment mainNavHost = fm.findFragmentByTag(navHostFragmentTags.get(currentItemId));
            if ((contactFragment == null || !contactFragment.isVisible()) &&
                    (aboutFragment == null || !aboutFragment.isVisible()) &&
                    mainNavHost != null) {
                fm.beginTransaction().show(mainNavHost).commit();
            }
        });



        StoryDatabaseHelper dbHelper = new StoryDatabaseHelper(this);
        SQLiteDatabase db = dbHelper.getReadableDatabase(); // or getWritableDatabase()

        if (savedInstanceState != null) {
            currentItemId = savedInstanceState.getInt("currentItemId", R.id.navigation_prophet);
        } else {
            currentItemId = R.id.navigation_prophet;
        }

        // Set selected item and show correct NavHostFragment
        binding.navView.setSelectedItemId(currentItemId);
        switchToNavHostFragment(currentItemId);

        binding.navView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();

            if (currentItemId == itemId) {
                // Already selected tab: pop to start destination
                NavHostFragment navHostFragment = navHostFragments.get(itemId);
                if (navHostFragment != null) {
                    NavController navController = navHostFragment.getNavController();
                    navController.popBackStack(navController.getGraph().getStartDestinationId(), false);
                }
                return true;
            } else {
                switchToNavHostFragment(itemId);
                return true;
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                FragmentManager fm = getSupportFragmentManager();
                Fragment contactFragment = fm.findFragmentByTag("extra_contact");
                Fragment aboutFragment = fm.findFragmentByTag("extra_about");

                if ((contactFragment != null && contactFragment.isVisible()) ||
                        (aboutFragment != null && aboutFragment.isVisible())) {
                    fm.popBackStack();

                    Fragment mainNavHost = fm.findFragmentByTag(navHostFragmentTags.get(currentItemId));
                    if (mainNavHost != null) {
                        fm.beginTransaction().show(mainNavHost).commit();
                    }
                    customBackArrow.setVisibility(View.GONE);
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

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        if (currentNavController == null || currentNavController.getCurrentDestination() == null) {
            return false;
        }
        int destId = currentNavController.getCurrentDestination().getId();

        if (destId == R.id.navigation_prophet ||
                destId == R.id.navigation_imams ||
                destId == R.id.navigation_sahaba ||
                destId == R.id.navigation_olama) {
            getMenuInflater().inflate(R.menu.main_menu, menu);
            return true;
        }
        return false;
    }

    private void switchToNavHostFragment(int itemId) {
        String tag = navHostFragmentTags.get(itemId);
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction ft = fm.beginTransaction();

        // Remove any existing extra page (Info/Contact) before showing the tab
        Fragment extra = fm.findFragmentByTag("extra_page");
        if (extra != null) {
            fm.beginTransaction().remove(extra).commitNow();
        }

        // Hide current NavHostFragment
        if (currentItemId != 0) {
            String currentTag = navHostFragmentTags.get(currentItemId);
            Fragment currentFragment = fm.findFragmentByTag(currentTag);
            if (currentFragment != null) {
                ft.hide(currentFragment);
            }
        }

        // Show or create new NavHostFragment for the selected tab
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

        // Add listener to update back arrow visibility and content inset
        currentNavController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            boolean isStartDestination = destination.getId() == controller.getGraph().getStartDestinationId();

            // Hide system back arrow (just in case)
            getSupportActionBar().setDisplayHomeAsUpEnabled(false);
            getSupportActionBar().setHomeButtonEnabled(false);
            toolbar.setNavigationIcon(null);

            // Show/hide your custom back arrow
            if (!isStartDestination) {
                customBackArrow.setVisibility(View.VISIBLE);
            } else {
                customBackArrow.setVisibility(View.GONE);
            }

            // Update 3-dot menu visibility
            invalidateOptionsMenu();
        });

        updateToolbar(itemId);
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
            toolbarLogo.setImageDrawable(null);
            toolbarTitle.setText(getString(R.string.app_name));
        }
    }

    public NavController getCurrentNavController() {
        return currentNavController;
    }

    @Override
    public boolean onSupportNavigateUp() {
        FragmentManager fm = getSupportFragmentManager();
        Fragment contactFragment = fm.findFragmentByTag("extra_contact");
        Fragment aboutFragment = fm.findFragmentByTag("extra_about");

        // If Contact or Info fragment is visible
        if ((contactFragment != null && contactFragment.isVisible()) ||
                (aboutFragment != null && aboutFragment.isVisible())) {

            // Pop the extra fragment (same as phone back)
            fm.popBackStack();

            // Show the main NavHostFragment again
            Fragment mainNavHost = fm.findFragmentByTag(navHostFragmentTags.get(currentItemId));
            if (mainNavHost != null) {
                fm.beginTransaction().show(mainNavHost).commit();
            }

            // Hide the back arrow if we return to home
            customBackArrow.setVisibility(View.GONE);
            return true;
        }

        // Otherwise, use NavController for normal back
        return currentNavController != null && currentNavController.navigateUp() || super.onSupportNavigateUp();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("currentItemId", currentItemId);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        // Prevent default system back arrow
        if (item.getItemId() == android.R.id.home) {
            return true;
        }

        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction ft = fm.beginTransaction();

        // Determine which fragment to show
        Fragment newFragment = null;
        String extraTag = null;

        if (item.getItemId() == R.id.action_about) {
            extraTag = "extra_about";
        } else if (item.getItemId() == R.id.action_contact_us) {
            extraTag = "extra_contact";
        }

        if (extraTag == null) return super.onOptionsItemSelected(item);

        // Check if the fragment already exists
        Fragment existingFragment = fm.findFragmentByTag(extraTag);

        binding.navView.setVisibility(View.GONE);

        // Hide the main NavHostFragment
        Fragment mainNavHost = fm.findFragmentByTag(navHostFragmentTags.get(currentItemId));
        if (mainNavHost != null) ft.hide(mainNavHost);

        // Hide all other extra fragments
        Fragment contactFragment = fm.findFragmentByTag("extra_contact");
        if (contactFragment != null && contactFragment != existingFragment) ft.hide(contactFragment);

        Fragment aboutFragment = fm.findFragmentByTag("extra_about");
        if (aboutFragment != null && aboutFragment != existingFragment) ft.hide(aboutFragment);

        if (existingFragment != null) {
            // Show existing fragment instead of creating a new one
            ft.show(existingFragment);
        } else {
            // Create new fragment
            if (extraTag.equals("extra_about")) {
                newFragment = new InfoFragment();
            } else if (extraTag.equals("extra_contact")) {
                newFragment = new ContactUsFragment();
            }
            if (newFragment != null) {
                ft.add(R.id.nav_host_container, newFragment, extraTag);
            }
        }

        // Clear all previous extra fragments from back stack
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStack("extra_contact", FragmentManager.POP_BACK_STACK_INCLUSIVE);
            fm.popBackStack("extra_about", FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }

        ft.addToBackStack(extraTag); // allow back press
        ft.commit();

        // Show custom back arrow for extra fragments
        customBackArrow.setVisibility(View.VISIBLE);

        updateToolbar(item.getItemId());
        return true;
    }

}
