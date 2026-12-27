package link.standen.michael.slideshow;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Parcelable;
import android.preference.PreferenceManager;
import androidx.annotation.NonNull;
import androidx.appcompat.widget.Toolbar;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import link.standen.michael.slideshow.adapter.FileItemArrayAdapter;
import link.standen.michael.slideshow.model.FileItem;
import link.standen.michael.slideshow.model.FileItemViewHolder;
import link.standen.michael.slideshow.util.FileItemHelper;
import link.standen.michael.slideshow.util.SafDocumentHelper;

/**
 * Slideshow main activity.
 */
public class MainActivity extends BaseActivity {

	private static final String TAG = MainActivity.class.getName();

	private static final String LIST_STATE = "listState";
	private static final String STATE_SAF_STACK = "safStack";
	private static final int REQUEST_OPEN_SAF_TREE = 42;
	private static final int SAF_MENU_GROUP = 0x30000;
	private static final int SAF_CD_ID_BASE = 0x10000;
	private static final int SAF_RM_ID_BASE = 0x20000;
	private Parcelable listState;
	private final ArrayList<Uri> safStack = new ArrayList<>();
	private final ArrayList<Uri> safMenuUris = new ArrayList<>();
	private final Map<String, String> safPathCache = new HashMap<>();

	private Toolbar toolbar;
	private String rootLocation;

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_main);
		toolbar = findViewById(R.id.toolbar);
		setSupportActionBar(toolbar);

		// Get path
		rootLocation = getRootLocation();

		boolean restoredSaf = false;
		if (savedInstanceState != null) {
			restoredSaf = SafDocumentHelper.isContentUri(currentPath);
			ArrayList<String> savedStack = savedInstanceState.getStringArrayList(STATE_SAF_STACK);
			if (savedStack != null) {
				for (String uri : savedStack) {
					safStack.add(Uri.parse(uri));
				}
			}
		}

		if (!restoredSaf) {
			// Path is external absolute directory
			if (currentPath == null) {
				currentPath = Environment.getExternalStorageDirectory().getAbsolutePath();
			}
			SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);
			if (preferences.getBoolean("remember_location", false)){
				// Override using remembered location
				currentPath = preferences.getString("remembered_location", currentPath);
				if (preferences.getBoolean("auto_start", false)){
					// Start the slideshow automatically
					startSlideshowAt(currentPath, preferences.getString("remembered_image", null), true);
					return;
				}
			}
			if (getIntent().hasExtra("path")){
				// Override using passed value
				currentPath = getIntent().getStringExtra("path");
			}
		}
	}

	@Override
	public boolean onPrepareOptionsMenu(Menu menu) {
		menu.removeGroup(SAF_MENU_GROUP);
		safMenuUris.clear();
		if (SafDocumentHelper.isSupported()) {
			List<Uri> treeUris = new ArrayList<>();
			for (UriPermission permission : getContentResolver().getPersistedUriPermissions()) {
				Uri uri = permission.getUri();
				if (permission.isReadPermission()
						&& SafDocumentHelper.isContentUri(uri.toString())
						&& !treeUris.contains(uri)) {
					treeUris.add(uri);
				}
			}
			int order = 160;
			for (Uri treeUri : treeUris) {
				int index = safMenuUris.size();
				safMenuUris.add(treeUri);
				String path = getSafTreePath(treeUri);
				MenuItem cd = menu.add(SAF_MENU_GROUP, SAF_CD_ID_BASE + index, order++,
						getString(R.string.action_saf_cd, path));
				cd.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
				MenuItem rm = menu.add(SAF_MENU_GROUP, SAF_RM_ID_BASE + index, order++,
						getString(R.string.action_saf_rm, path));
				rm.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
			}
		}
		return super.onPrepareOptionsMenu(menu);
	}

	@Override
	public boolean onOptionsItemSelected(MenuItem item) {
		int itemId = item.getItemId();
		if (itemId == R.id.action_saf_add) {
			openSafPicker();
			return true;
		}
		if (itemId >= SAF_CD_ID_BASE && itemId < SAF_CD_ID_BASE + 0x10000) {
			int index = itemId - SAF_CD_ID_BASE;
			if (index >= 0 && index < safMenuUris.size()) {
				openSafTree(safMenuUris.get(index));
			}
			return true;
		}
		if (itemId >= SAF_RM_ID_BASE && itemId < SAF_RM_ID_BASE + 0x10000) {
			int index = itemId - SAF_RM_ID_BASE;
			if (index >= 0 && index < safMenuUris.size()) {
				removeSafTree(safMenuUris.get(index));
			}
			return true;
		}
		return super.onOptionsItemSelected(item);
	}

	private String getSafTreePath(Uri treeUri) {
		String key = treeUri.toString();
		String cached = safPathCache.get(key);
		if (cached != null) {
			return cached;
		}
		Uri rootUri = SafDocumentHelper.getTreeRootDocumentUri(treeUri);
		String name = SafDocumentHelper.getDisplayName(this, rootUri);
		if (name == null || name.isEmpty()) {
			name = treeUri.getLastPathSegment();
		}
		safPathCache.put(key, name);
		return name;
	}

	private void openSafTree(Uri treeUri) {
		safStack.clear();
		currentPath = SafDocumentHelper.getTreeRootDocumentUri(treeUri).toString();
		updateListView();
	}

	private void removeSafTree(Uri treeUri) {
		int flags = 0;
		for (UriPermission permission : getContentResolver().getPersistedUriPermissions()) {
			if (treeUri.equals(permission.getUri())) {
				if (permission.isReadPermission()) {
					flags |= Intent.FLAG_GRANT_READ_URI_PERMISSION;
				}
				if (permission.isWritePermission()) {
					flags |= Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
				}
				break;
			}
		}
		if (flags == 0) {
			return;
		}
		try {
			getContentResolver().releasePersistableUriPermission(treeUri, flags);
		} catch (SecurityException e) {
			Log.w(TAG, "Unable to release SAF tree permission", e);
			return;
		}
		safPathCache.remove(treeUri.toString());
		if (isSafMode() && currentPath != null && currentPath.startsWith(treeUri.toString())) {
			returnToLocalRoot();
		}
		Toast.makeText(this, R.string.saf_permission_removed, Toast.LENGTH_SHORT).show();
		invalidateOptionsMenu();
	}

	private boolean isSafMode() {
		return SafDocumentHelper.isContentUri(currentPath);
	}

	private void openSafPicker() {
		if (!SafDocumentHelper.isSupported()) {
			Toast.makeText(this, R.string.saf_not_supported, Toast.LENGTH_SHORT).show();
			return;
		}
		Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
		intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
				| Intent.FLAG_GRANT_WRITE_URI_PERMISSION
				| Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
		startActivityForResult(intent, REQUEST_OPEN_SAF_TREE);
	}

	@Override
	protected void onActivityResult(int requestCode, int resultCode, Intent data) {
		super.onActivityResult(requestCode, resultCode, data);
		if (requestCode == REQUEST_OPEN_SAF_TREE && resultCode == RESULT_OK && data != null) {
			Uri treeUri = data.getData();
			if (treeUri == null || !SafDocumentHelper.isSupported()) {
				return;
			}
			int takeFlags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION
					| Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
			try {
				getContentResolver().takePersistableUriPermission(treeUri, takeFlags);
			} catch (SecurityException e) {
				Log.w(TAG, "Unable to persist SAF tree permission", e);
			}
			openSafTree(treeUri);
		}
	}

	private void returnToLocalRoot() {
		safStack.clear();
		currentPath = rootLocation.isEmpty() ? "/" : rootLocation;
		updateListView();
	}

	@Override
	protected void onStart() {
		super.onStart();

		showChangeLog(false);

		// Permission check
		if (isSafMode() || isStoragePermissionGranted()){
			updateListView();
		}
		// else wait for permission handler to continue
	}

	@Override
	protected void onResume(){
		super.onResume();
		// Update the root location in case preferences changed
		rootLocation = getRootLocation();
		if (!isSafMode() && !currentPath.contains(rootLocation)){
			// Changed from root to non-root preference while in an upper directory. Reset
			currentPath = rootLocation;
			updateListView();
		}
		// Restore the list view scroll location
		if (listState != null) {
			((ListView) findViewById(android.R.id.list)).onRestoreInstanceState(listState);
		}
		listState = null;
	}

	@Override
	protected void onRestoreInstanceState(Bundle savedInstanceState){
		super.onRestoreInstanceState(savedInstanceState);
		listState = savedInstanceState.getParcelable(LIST_STATE);
	}

	protected void onSaveInstanceState(Bundle outState) {
		super.onSaveInstanceState(outState);
		listState = ((ListView) findViewById(android.R.id.list)).onSaveInstanceState();
		outState.putParcelable(LIST_STATE, listState);
		ArrayList<String> stack = new ArrayList<>();
		for (Uri uri : safStack) {
			stack.add(uri.toString());
		}
		outState.putStringArrayList(STATE_SAF_STACK, stack);
	}

	private void updateListView(){
		if (isSafMode()) {
			updateSafListView();
			return;
		}
		fileList = new FileItemHelper(this).getFileList(currentPath);
		FileItemHelper fileItemHelper = new FileItemHelper(this);

		if (currentPath.equals(Environment.getExternalStorageDirectory().getAbsolutePath())) {
			// Put a star on special folders
			String[] specialPaths = new String[]{
					Environment.DIRECTORY_DCIM,
					Environment.DIRECTORY_PICTURES
			};
			for (String path : specialPaths) {
				FileItem specialItem = fileItemHelper.createFileItem(
						Environment.getExternalStoragePublicDirectory(path));
				int index = fileList.indexOf(specialItem);
				if (index != -1) {
					fileList.get(index).setIsSpecial();
				}
			}
		}

		// Set title
		this.setTitle(currentPath.replace(rootLocation, "") + File.separatorChar);
		if (!new File(currentPath).canRead()){
			this.setTitle(String.format("%s %s",
					getTitle(),
					getResources().getString(R.string.inaccessible)));

			// Add Go Home item
			fileList.clear();
			fileList.add(fileItemHelper.createGoHomeFileItem());
		} else if (PreferenceManager.getDefaultSharedPreferences(this).getBoolean("play_from_here", false)) {
			fileList.add(0, fileItemHelper.createPlayFileItem());
		}

		ListView listView = findViewById(android.R.id.list);
		listView.setAdapter(new FileItemArrayAdapter(this, fileList));
		listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
			@Override
			public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
				FileItem fileItem = ((FileItemViewHolder) view.getTag()).getFileItem();
				handleFileItemClick(fileItem);
			}
		});
		setupTitleLongClick();
	}

	private void updateSafListView() {
		final Uri currentUri = Uri.parse(currentPath);
		List<FileItem> safItems = new FileItemHelper(this).getFileList(currentPath);
		fileList = safItems;
		String name = SafDocumentHelper.getDisplayName(this, currentUri);
		if (name == null || name.isEmpty()) {
			name = currentUri.getLastPathSegment();
		}
		setTitle(getString(R.string.saf_title, buildSafDisplayPath(name)));
		ListView listView = findViewById(android.R.id.list);
		listView.setAdapter(new FileItemArrayAdapter(this, fileList));
		listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
			@Override
			public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
				FileItem fileItem = ((FileItemViewHolder) view.getTag()).getFileItem();
				handleFileItemClick(fileItem);
			}
		});
		setupTitleLongClick();
	}

	private void setupTitleLongClick() {
		if (toolbar == null) {
			return;
		}
		View.OnLongClickListener listener = new View.OnLongClickListener() {
			@Override
			public boolean onLongClick(View view) {
				return copySafUri();
			}
		};
		toolbar.setOnLongClickListener(listener);
		CharSequence title = getTitle();
		if (title != null) {
			TextView titleView = findTitleTextView(toolbar, title.toString());
			if (titleView != null) {
				titleView.setOnLongClickListener(listener);
			}
		}
	}

	private TextView findTitleTextView(ViewGroup parent, String title) {
		for (int i = 0; i < parent.getChildCount(); i++) {
			View child = parent.getChildAt(i);
			if (child instanceof TextView
					&& title.contentEquals(((TextView) child).getText())) {
				return (TextView) child;
			}
			if (child instanceof ViewGroup) {
				TextView titleView = findTitleTextView((ViewGroup) child, title);
				if (titleView != null) {
					return titleView;
				}
			}
		}
		return null;
	}

	private boolean copySafUri() {
		if (!isSafMode() || currentPath == null) {
			return false;
		}
		ClipboardManager clipboard =
				(ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
		if (clipboard != null) {
			clipboard.setPrimaryClip(ClipData.newPlainText("SAF URI", currentPath));
			Toast.makeText(this, R.string.saf_uri_copied, Toast.LENGTH_SHORT).show();
		}
		return true;
	}

	private String buildSafDisplayPath(String currentName) {
		StringBuilder path = new StringBuilder();
		for (Uri uri : safStack) {
			String name = SafDocumentHelper.getDisplayName(this, uri);
			if (name == null || name.isEmpty()) {
				name = uri.getLastPathSegment();
			}
			path.append(name).append('/');
		}
		path.append(currentName);
		return path.toString();
	}

	private void handleFileItemClick(FileItem fileItem) {
		if (fileItem.getIsDirectory()) {
			if (isSafMode()) {
				safStack.add(Uri.parse(currentPath));
			}
			currentPath = fileItem.getPath();
			updateListView();
		} else if (fileItem.getIsSpecial() || new FileItemHelper(MainActivity.this).isImage(fileItem)){
			// Only open images
			startSlideshowAt(currentPath, fileItem.getPath(), false);
		}
	}

	/**
	 * Begin a slideshow at the given point
	 * @param folderPath The folder location
	 * @param filePath The file path
	 */
	private void startSlideshowAt(String folderPath, String filePath, boolean autoStart){
		Log.i(TAG, String.format("Calling slideshow at %s %s", folderPath, filePath));
		Intent intent = new Intent(MainActivity.this, ImageActivity.class);
		intent.putExtra("currentPath", folderPath);
		intent.putExtra("imagePath", filePath);
		intent.putExtra("autoStart", autoStart);
		this.startActivity(intent);
	}

	/**
	 * Goes up a directory, unless at the top, then exits
	 */
	@Override
	public void onBackPressed(){
		if (isSafMode()) {
			if (!safStack.isEmpty()) {
				currentPath = safStack.remove(safStack.size() - 1).toString();
				updateListView();
			} else {
				returnToLocalRoot();
			}
			return;
		}
		if (currentPath.equals(rootLocation)) {
			super.onBackPressed();
		} else {
			currentPath = currentPath.substring(0, currentPath.lastIndexOf(File.separatorChar));
			updateListView();
		}
	}

	/**
	 * Permissions checker
	 */
	private boolean isStoragePermissionGranted() {
		if (Build.VERSION.SDK_INT >= 23) {
			if (checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
				Log.v(TAG,"Permission is granted");
				return true;
			} else {
				Log.v(TAG,"Permission is revoked");
				requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 1);
				return false;
			}
		} else {
			// Permission is automatically granted on sdk<23 upon installation
			Log.v(TAG,"Permission is granted");
			return true;
		}
	}

	/**
	 * Permissions handler
	 */
	@Override
	public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
		super.onRequestPermissionsResult(requestCode, permissions, grantResults);
		if (permissions.length > 0) {
			Log.v(TAG, "Permission: " + permissions[0] + " was " + grantResults[0]);
			if (grantResults[0] == PackageManager.PERMISSION_GRANTED) {
				updateListView();
			}
		}
	}

}
