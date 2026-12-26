package io.github.asxcro.watcher;

final class Modes {
    static final int OFF=0, TITLE=1, FULL=2, DEFAULT=-1;
    static int resolve(int global,int override,boolean legacy,boolean paused){
        if(paused)return OFF;
        int choice=override==DEFAULT?(global==DEFAULT?(legacy?TITLE:OFF):global):override;
        return choice==FULL||choice==TITLE?choice:OFF;
    }
}
