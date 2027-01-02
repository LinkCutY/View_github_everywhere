package everywhere;

// Shared by touch, wheel, keyboard and the on-screen controls.
final class ReaderMode {
    static final String[] NAMES={"连续","单页","网格"};
    static final String[] ICONS={"continuous","single","tiles"};
    final App app;
    int sheets=1,visible=12;
    boolean menu;
    ReaderMode(App app){this.app=app;}
    boolean single(){
        return !menu && app.zoom==null && app.page==App.HOME && app.state.options.view==1;
    }
    void select(int view){
        State s=app.state;
        menu=false;
        if(view<0||view>2||s.options.view==view){app.host.draw();return;}
        s.options.view=view;
        for(State stream:new State[]{s,app.discovery,app.previousStream}){
            if(stream==null)continue;
            stream.firstCard=stream.position;
            stream.cardOffset=stream.sheet=0;
        }
        sheets=1;
        app.requestMore=false;
        app.translateVisible();
        app.persist();app.host.draw();
    }
    boolean canTurn(int direction,boolean horizontal){
        State s=app.state;
        int target=(horizontal?s.sheet:s.position)+direction;
        return target>=0 && target<(horizontal?sheets:s.feed.size());
    }
    boolean turn(int direction,boolean horizontal){
        State s=app.state;
        if(!single() || s.feed.isEmpty() || direction==0)return false;
        if(!canTurn(direction,horizontal)){
            if(horizontal)app.say(sheets==1?"本项目只有一页":"已到"+(direction<0?"首页":"末页"));
            else if(direction<0)app.say("已经是第一个项目");
            else if(app.daily())app.say("今日精选已读完");
            else if(!app.loading)app.load(false);
            else app.say("正在加载下一批项目");
            return false;
        }
        if(horizontal)s.sheet+=direction;
        else{
            s.firstCard=s.position+direction;
            s.cardOffset=0;
            sheets=1;
            app.reading(s.firstCard);
            if(direction>0 && s.position>=s.feed.size()-3 && !app.daily() && !app.loading && app.error.isEmpty())app.append();
        }
        app.saveSoon();app.host.draw();
        return true;
    }
}
