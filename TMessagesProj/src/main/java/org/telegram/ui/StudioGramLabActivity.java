package org.telegram.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.Theme;

/** Compatibility entry for local ADB tooling. The chats toolbar uses the same native fragment. */
public final class StudioGramLabActivity extends Activity {
    private INavigationLayout layout;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        Theme.createCommonResources(this);
        layout = INavigationLayout.newLayout(this, false);
        layout.setFragmentStack(new java.util.ArrayList<>());
        setContentView(layout.getView());
        layout.addFragmentToStack(new StudioGramLabFragment(this::finish));
    }

    @Override
    protected void onDestroy() {
        if (layout != null) layout.removeAllFragments();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        var page = layout.getLastFragment();
        if (page == null || page.onBackPressed(true)) finish();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        var page = layout.getLastFragment();
        if (page != null) page.onActivityResultFragment(requestCode, resultCode, data);
    }
}
