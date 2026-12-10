package com.aurora.launcher;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class WorkspaceDrag {
    final List<AppCatalog.Entry> entries;
    WorkspaceDrag(List<AppCatalog.Entry> entries){this.entries=new ArrayList<>(entries);}
    Set<String> keys(){
        Set<String> result=new LinkedHashSet<>();
        for(AppCatalog.Entry entry:entries)result.add(entry.component.flattenToString());
        return result;
    }
    boolean contains(AppCatalog.Entry entry){return keys().contains(entry.component.flattenToString());}
}
