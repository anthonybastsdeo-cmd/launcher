package com.aurora.launcher;
import android.app.Activity;
import android.content.Context;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.os.Process;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Android's supported launcher shortcut API. No private interfaces or elevated permissions. */
final class NativeShortcuts {
    static List<ShortcutInfo> list(Activity activity,AppCatalog.Entry entry){
        if(!(activity instanceof MainActivity)||!((MainActivity)activity).jarvisCanAct())return Collections.emptyList();
        if(!activity.getSharedPreferences("aurora",0).getBoolean("nativeAppShortcuts",true))return Collections.emptyList();
        LauncherApps manager=activity.getSystemService(LauncherApps.class);
        if(manager==null)return Collections.emptyList();
        try{
            if(!manager.hasShortcutHostPermission())return Collections.emptyList();
            LauncherApps.ShortcutQuery query=new LauncherApps.ShortcutQuery()
                .setPackage(entry.component.getPackageName())
                .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC|LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST);
            List<ShortcutInfo> all=manager.getShortcuts(query,Process.myUserHandle());
            List<ShortcutInfo> result=new ArrayList<>();
            if(all!=null)for(ShortcutInfo item:all){
                if(item.isEnabled()&&item.getShortLabel()!=null&&item.getShortLabel().length()>0){
                    result.add(item);if(result.size()>=4)break;
                }
            }
            return result;
        }catch(RuntimeException denied){return Collections.emptyList();}
    }
    static void open(Activity activity,ShortcutInfo info){
        if(!(activity instanceof MainActivity)||!((MainActivity)activity).jarvisCanAct())return;
        LauncherApps manager=activity.getSystemService(LauncherApps.class);
        try{
            if(manager!=null&&manager.hasShortcutHostPermission()){
                manager.startShortcut(info.getPackage(),info.getId(),null,null,Process.myUserHandle());
                return;
            }
        }catch(RuntimeException unavailable){}
        Toast.makeText(activity,"Atalho indisponível neste aparelho",Toast.LENGTH_SHORT).show();
    }
}
