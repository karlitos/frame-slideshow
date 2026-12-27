package link.standen.michael.slideshow.util;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.DocumentsContract;
import android.util.Log;

import java.net.URLConnection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import link.standen.michael.slideshow.model.FileItem;

/**
 * Minimal Storage Access Framework helper used by the SAF proof of concept.
 * All document URIs are tree-scoped (content://authority/tree/treeId/document/docId).
 */
public final class SafDocumentHelper {

	private static final String TAG = SafDocumentHelper.class.getName();

	private static final String[] CHILDREN_PROJECTION = new String[]{
			DocumentsContract.Document.COLUMN_DOCUMENT_ID,
			DocumentsContract.Document.COLUMN_DISPLAY_NAME,
			DocumentsContract.Document.COLUMN_MIME_TYPE
	};

	private static final String[] DOCUMENT_PROJECTION = new String[]{
			DocumentsContract.Document.COLUMN_DOCUMENT_ID,
			DocumentsContract.Document.COLUMN_DISPLAY_NAME,
			DocumentsContract.Document.COLUMN_MIME_TYPE,
			DocumentsContract.Document.COLUMN_SIZE,
			DocumentsContract.Document.COLUMN_LAST_MODIFIED
	};

	private SafDocumentHelper() {
	}

	public static boolean isSupported() {
		return Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP;
	}

	public static boolean isContentUri(String path) {
		return path != null && path.startsWith("content://");
	}

	/**
	 * Converts the tree URI returned by ACTION_OPEN_DOCUMENT_TREE into the URI of its root document.
	 */
	public static Uri getTreeRootDocumentUri(Uri treeUri) {
		String treeDocumentId = DocumentsContract.getTreeDocumentId(treeUri);
		return DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocumentId);
	}

	/**
	 * Lists the direct children of a SAF document, or returns null on failure.
	 */
	public static List<FileItem> listChildren(Context context, Uri parentDocumentUri) {
		if (!isSupported()) {
			return null;
		}
		List<FileItem> items = new ArrayList<>();
		ContentResolver resolver = context.getContentResolver();
		Cursor cursor = null;
		try {
			String parentDocumentId = DocumentsContract.getDocumentId(parentDocumentUri);
			Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
					parentDocumentUri, parentDocumentId);
			cursor = resolver.query(childrenUri, CHILDREN_PROJECTION, null, null, null);
			if (cursor != null) {
				while (cursor.moveToNext()) {
					String documentId = cursor.getString(0);
					String displayName = cursor.getString(1);
					String mimeType = cursor.getString(2);
					boolean isDirectory = DocumentsContract.Document.MIME_TYPE_DIR.equals(mimeType);

					FileItem item = new FileItem();
					item.setName(displayName != null ? displayName : documentId);
					item.setIsDirectory(isDirectory);
					item.setUri(DocumentsContract.buildDocumentUriUsingTree(
							parentDocumentUri, documentId));
					if (!isDirectory) {
						boolean isImage = mimeType != null && mimeType.startsWith("image/");
						if (!isImage) {
							String guessed = URLConnection.guessContentTypeFromName(item.getName());
							isImage = guessed != null && guessed.startsWith("image/");
						}
						item.setIsImage(isImage);
					}
					items.add(item);
				}
			}
		} catch (Exception e) {
			Log.e(TAG, "Unable to list SAF children for " + parentDocumentUri, e);
			return null;
		} finally {
			if (cursor != null) {
				cursor.close();
			}
		}

		Collections.sort(items, new Comparator<FileItem>() {
			@Override
			public int compare(FileItem first, FileItem second) {
				boolean firstIsDirectory = Boolean.TRUE.equals(first.getIsDirectory());
				boolean secondIsDirectory = Boolean.TRUE.equals(second.getIsDirectory());
				if (firstIsDirectory != secondIsDirectory) {
					return firstIsDirectory ? -1 : 1;
				}
				return first.getName().compareToIgnoreCase(second.getName());
			}
		});
		return items;
	}

	/**
	 * Reads the common metadata of a SAF document, or returns null if it cannot be queried.
	 */
	public static DocumentInfo getDocumentInfo(Context context, Uri documentUri) {
		if (!isSupported()) {
			return null;
		}
		Cursor cursor = null;
		try {
			cursor = context.getContentResolver().query(
					documentUri, DOCUMENT_PROJECTION, null, null, null);
			if (cursor != null && cursor.moveToFirst()) {
				DocumentInfo info = new DocumentInfo();
				int nameIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
				int mimeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE);
				int sizeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE);
				int modifiedIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED);
				info.name = nameIndex >= 0 && !cursor.isNull(nameIndex)
						? cursor.getString(nameIndex) : null;
				info.mimeType = mimeIndex >= 0 && !cursor.isNull(mimeIndex)
						? cursor.getString(mimeIndex) : null;
				info.size = sizeIndex >= 0 && !cursor.isNull(sizeIndex)
						? cursor.getLong(sizeIndex) : -1;
				info.lastModified = modifiedIndex >= 0 && !cursor.isNull(modifiedIndex)
						? cursor.getLong(modifiedIndex) : -1;
				return info;
			}
		} catch (Exception e) {
			Log.e(TAG, "Unable to query SAF document " + documentUri, e);
		} finally {
			if (cursor != null) {
				cursor.close();
			}
		}
		return null;
	}

	public static String getDisplayName(Context context, Uri documentUri) {
		DocumentInfo info = getDocumentInfo(context, documentUri);
		if (info != null && info.name != null && !info.name.isEmpty()) {
			return info.name;
		}
		return documentUri.getLastPathSegment();
	}

	public static String getMimeType(Context context, Uri documentUri) {
		DocumentInfo info = getDocumentInfo(context, documentUri);
		return info != null ? info.mimeType : null;
	}

	public static boolean deleteDocument(Context context, Uri documentUri) {
		if (!isSupported()) {
			return false;
		}
		try {
			return DocumentsContract.deleteDocument(context.getContentResolver(), documentUri);
		} catch (Exception e) {
			Log.e(TAG, "Unable to delete SAF document " + documentUri, e);
			return false;
		}
	}

	public static boolean documentExists(Context context, Uri documentUri) {
		if (!isSupported()) {
			return false;
		}
		Cursor cursor = null;
		try {
			cursor = context.getContentResolver().query(
					documentUri,
					new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID},
					null, null, null);
			if (cursor == null) {
				// Some providers return no cursor on transient errors; avoid exiting the slideshow wrongly.
				return true;
			}
			return cursor.moveToFirst();
		} catch (Exception e) {
			Log.e(TAG, "Unable to check SAF document " + documentUri, e);
			return true;
		} finally {
			if (cursor != null) {
				cursor.close();
			}
		}
	}

	public static class DocumentInfo {
		public String name;
		public String mimeType;
		public long size = -1;
		public long lastModified = -1;
	}
}
