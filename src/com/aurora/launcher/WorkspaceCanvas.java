package com.aurora.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.ViewGroup;

/** Actual measured width determines the grid, including split-screen layouts. */
final class WorkspaceCanvas extends ViewGroup {
    private final int columns,rowHeight,gap;
    private final boolean guides;
    private final Paint guidePaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private int usedRows=0;

    WorkspaceCanvas(Context context,int columns,int rowHeight,int gap,boolean guides){
        super(context);
        this.columns=columns;this.rowHeight=rowHeight;this.gap=gap;this.guides=guides;
        setClipChildren(false);
        setClipToPadding(false);
        setWillNotDraw(!guides);
    }
    void addCell(View view,WorkspacePacking.Cell cell){
        usedRows=Math.max(usedRows,cell.y+cell.height);
        addView(view,new Slot(cell));
    }
    private static final class Slot extends LayoutParams{
        final WorkspacePacking.Cell cell;
        Slot(WorkspacePacking.Cell cell){super(0,0);this.cell=cell;}
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        int width=MeasureSpec.getSize(widthSpec);
        for(int i=0;i<getChildCount();i++){
            View v=getChildAt(i);WorkspacePacking.Cell c=((Slot)v.getLayoutParams()).cell;
            int w=Math.max(0,(c.x+c.width)*width/columns-c.x*width/columns-gap);
            int h=Math.max(0,c.height*rowHeight-gap);
            v.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(resolveSize(width,widthSpec),resolveSize(usedRows*rowHeight,heightSpec));
    }
    @Override protected void onLayout(boolean changed,int left,int top,int right,int bottom){
        int width=right-left;
        for(int i=0;i<getChildCount();i++){
            View v=getChildAt(i);WorkspacePacking.Cell c=((Slot)v.getLayoutParams()).cell;
            int x=c.x*width/columns+gap/2,y=c.y*rowHeight+gap/2;
            v.layout(x,y,x+v.getMeasuredWidth(),y+v.getMeasuredHeight());
        }
    }
    float cellWidth(){return getWidth()/(float)columns;}
    int cellHeight(){return rowHeight;}
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        if(!guides)return;
        guidePaint.setColor(0x4499d5ff);
        guidePaint.setStrokeWidth(Math.max(1,getResources().getDisplayMetrics().density*.7f));
        for(int col=0;col<=columns;col++){
            float x=col*getWidth()/(float)columns;
            canvas.drawLine(x,0,x,getHeight(),guidePaint);
        }
        for(int row=0;row<=usedRows;row++)canvas.drawLine(0,row*rowHeight,getWidth(),row*rowHeight,guidePaint);
    }
}
