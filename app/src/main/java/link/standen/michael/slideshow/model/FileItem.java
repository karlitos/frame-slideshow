package link.standen.michael.slideshow.model;

import android.net.Uri;
import androidx.annotation.NonNull;

import java.io.File;

import link.standen.michael.slideshow.R;

/**
 * Model object for a file item.
 */
public class FileItem implements Comparable<FileItem> {

	private String name;
	private String path;
	private String pathUri;
	private Uri uri;
	private Boolean isDirectory;
	/**
	 * At some point a thumbnail has failed generation.
	 */
	private Boolean hasNoThumbnail = Boolean.FALSE;

	/**
	 * File passes the MIME type test.
	 */
	private Boolean isImage;

	private Boolean isSpecial = Boolean.FALSE;

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getPath() {
		return path;
	}

	public void setPath(String path) {
		this.path = path;
		this.uri = Uri.fromFile(new File(path));
		this.pathUri = this.uri.toString();
	}

	public Uri getUri() {
		if (this.uri != null) {
			return this.uri;
		}
		return this.path != null ? Uri.fromFile(new File(this.path)) : null;
	}

	public void setUri(Uri uri) {
		this.uri = uri;
		this.path = uri.toString();
		this.pathUri = this.path;
	}

	public Boolean getIsDirectory() {
		return isDirectory;
	}

	public void setIsDirectory(Boolean directory) {
		isDirectory = directory;
	}

	@Override
	public int compareTo(@NonNull FileItem other) {
		if (this.getIsDirectory() == other.getIsDirectory()) {
			return this.getPath().compareToIgnoreCase(other.getPath());
		} else {
			return this.getIsDirectory() ? -1 : 1;
		}
	}

	@Override
	public boolean equals(Object other){
		return !(other == null || !(other instanceof FileItem)) &&
				this.getPath().equals(((FileItem)other).getPath());
	}

	public boolean couldHaveThumbnail(){
		return !(isDirectory || isSpecial);
	}

	/**
	 * Get the drawable image resource for the file item.
	 */
	public int getImageResource(){
		if (isSpecial) {
			if (isDirectory) {
				// Special Directory
				return R.mipmap.special_folder;
			} else {
				// Special Play
				return R.mipmap.play_folder;
			}
		} else if (isDirectory) {
			// Directory
			return R.mipmap.folder;
		} else if (hasNoThumbnail) {
			// Something unknown
			return R.mipmap.unknown;
		} else {
			// Loading
			return R.mipmap.loading;
		}
	}

	public Boolean getIsImage() {
		return isImage;
	}

	public void setIsImage(Boolean isImage) {
		this.isImage = isImage;
	}

	public boolean getIsSpecial() {
		return isSpecial;
	}

	public void setIsSpecial() {
		this.isSpecial = true;
	}

	public String getPathUri() {
		return this.pathUri;
	}

	public void setHasNoThumbnail() {
		this.hasNoThumbnail = true;
	}
}
