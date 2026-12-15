package app.hutaoking.mellow;
import android.content.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.provider.OpenableColumns;
import java.io.*;

public final class ApkProvider extends ContentProvider {
    static final Uri URI=Uri.parse("content://app.hutaoking.mellow.updates/Aster.apk");
    static File file(Context c){return new File(c.getCacheDir(),"Aster-update.apk");}
    public boolean onCreate(){return true;}
    public String getType(Uri u){return URI.equals(u)?"application/vnd.android.package-archive":null;}
    public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
        if(!URI.equals(u)||!"r".equals(mode))throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file(getContext()),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Cursor query(Uri u,String[] fields,String selection,String[] args,String sort){
        if(!URI.equals(u))return null;
        String[] columns=fields!=null?fields:new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor c=new MatrixCursor(columns);MatrixCursor.RowBuilder row=c.newRow();
        for(String name:columns){
            if(OpenableColumns.DISPLAY_NAME.equals(name))row.add("Aster.apk");
            else if(OpenableColumns.SIZE.equals(name))row.add(file(getContext()).length());
            else row.add(null);
        }
        return c;
    }
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
