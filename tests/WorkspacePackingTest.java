package com.aurora.launcher;

import java.util.*;

public final class WorkspacePackingTest {
    private static int checks;
    private static void check(boolean condition) {
        if(!condition)throw new AssertionError("Workspace check "+(checks+1));
        checks++;
    }
    private static void verify(List<WorkspacePacking.Span> spans,int columns,int rows){
        List<WorkspacePacking.Cell> placed=WorkspacePacking.pack(spans,columns,rows);
        check(placed.size()==spans.size());
        Map<Integer,boolean[][]> pages=new HashMap<>();
        int lastPage=0;
        for(int i=0;i<placed.size();i++){
            WorkspacePacking.Cell c=placed.get(i);
            check(c.index==i && c.page>=lastPage);
            check(c.width>=1 && c.height>=1 && c.x>=0 && c.y>=0);
            check(c.x+c.width<=columns && c.y+c.height<=rows);
            check(c.width==Math.max(1,Math.min(columns,spans.get(i).width)));
            check(c.height==Math.max(1,Math.min(rows,spans.get(i).height)));
            boolean[][] grid=pages.computeIfAbsent(c.page,p->new boolean[rows][columns]);
            for(int y=c.y;y<c.y+c.height;y++)for(int x=c.x;x<c.x+c.width;x++){
                check(!grid[y][x]);grid[y][x]=true;
            }
            lastPage=c.page;
        }
    }
    public static void main(String[] args){
        check(WorkspacePacking.pack(Collections.emptyList(),4,3).isEmpty());
        List<WorkspacePacking.Span> normal=new ArrayList<>();
        for(int i=0;i<30;i++)normal.add(new WorkspacePacking.Span(1,1));
        List<WorkspacePacking.Cell> packed=WorkspacePacking.pack(normal,4,3);
        check(packed.get(11).page==0 && packed.get(12).page==1);
        check(packed.get(12).x==0 && packed.get(12).y==0);
        verify(normal,4,3);
        Random random=new Random(20261203);
        for(int cols=3;cols<=5;cols++)for(int rows=2;rows<=5;rows++)
            for(int run=0;run<30;run++){
                List<WorkspacePacking.Span> spans=new ArrayList<>();
                for(int i=0;i<40;i++)spans.add(new WorkspacePacking.Span(random.nextInt(8)-1,random.nextInt(8)-1));
                verify(spans,cols,rows);
            }
        List<String> original=Arrays.asList("A","B","C","D","E","F");
        Set<String> selected=new LinkedHashSet<>(Arrays.asList("B","E"));
        check(WorkspacePacking.moveGroup(original,selected,"F").equals(Arrays.asList("A","C","D","B","E","F")));
        check(WorkspacePacking.moveGroup(original,selected,"A").equals(Arrays.asList("B","E","A","C","D","F")));
        check(WorkspacePacking.moveGroup(original,selected,"B").equals(original));
        check(WorkspacePacking.moveGroup(original,selected,"X").equals(original));
        check(WorkspacePacking.moveGroup(original,Collections.singleton("X"),"A").equals(original));
        check(original.equals(Arrays.asList("A","B","C","D","E","F")));
        System.out.println(checks+" verificações de empacotamento e seleção aprovadas.");
    }
}
