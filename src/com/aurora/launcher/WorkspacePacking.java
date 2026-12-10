package com.aurora.launcher;

import java.util.ArrayList;
import java.util.List;

/** Deterministic first-fit packing. Resize preferences survive a smaller screen. */
final class WorkspacePacking {
    static final class Span {
        final int width,height;
        Span(int width,int height){this.width=width;this.height=height;}
    }
    static final class Cell {
        final int index,page,x,y,width,height;
        Cell(int index,int page,int x,int y,int width,int height){
            this.index=index;this.page=page;this.x=x;this.y=y;this.width=width;this.height=height;
        }
    }
    static List<Cell> pack(List<Span> spans,int columns,int rows){
        if(columns<1||rows<1)throw new IllegalArgumentException("Invalid grid");
        List<Cell> placed=new ArrayList<>();
        boolean[][] occupied=new boolean[rows][columns];
        int page=0;
        for(int i=0;i<spans.size();i++){
            Span span=spans.get(i);
            int w=Math.max(1,Math.min(columns,span.width));
            int h=Math.max(1,Math.min(rows,span.height));
            int position=find(occupied,w,h);
            if(position<0){
                page++;
                occupied=new boolean[rows][columns];
                position=0;
            }
            int x=position%columns,y=position/columns;
            for(int row=y;row<y+h;row++)
                for(int col=x;col<x+w;col++)occupied[row][col]=true;
            placed.add(new Cell(i,page,x,y,w,h));
        }
        return placed;
    }
    private static int find(boolean[][] grid,int w,int h){
        int rows=grid.length,columns=grid[0].length;
        for(int y=0;y<=rows-h;y++){
            for(int x=0;x<=columns-w;x++){
                boolean free=true;
                for(int row=y;row<y+h&&free;row++)
                    for(int col=x;col<x+w;col++)if(grid[row][col]){free=false;break;}
                if(free)return y*columns+x;
            }
        }
        return -1;
    }

    static <T> List<T> moveGroup(List<T> original,java.util.Set<T> selected,T destination){
        List<T> result=new ArrayList<>(original);
        if(selected.contains(destination)||!result.contains(destination))return result;
        List<T> group=new ArrayList<>();
        for(T item:original)if(selected.contains(item))group.add(item);
        if(group.isEmpty())return result;
        result.removeAll(group);
        result.addAll(result.indexOf(destination),group);
        return result;
    }
}
