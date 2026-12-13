package tw.local.ailinksync;

/** Connection-scoped capture. Only authenticated, fully completed sessions are emitted. */
final class BackgroundCapture {
    private final HandshakeSession handshake=new HandshakeSession(HandshakeTea::protocol);
    private final EightSession session=new EightSession();
    private boolean started,ready,pending;
    private byte[] queued;
    byte[] start(byte[] nonce) {
        reset();
        started=true;
        pending=true;
        return handshake.start(nonce);
    }
    boolean ready(){return ready;}
    boolean failed(){return handshake.state()==HandshakeSession.State.FAILED;}
    boolean started(){return started;}
    void reset(){
        handshake.fail();session.reset();session.takeCompleted();
        started=false;ready=false;pending=false;queued=null;
    }
    byte[] control(byte[] frame){
        if(!started||failed())return null;
        byte[] response=handshake.receive(frame);
        if(failed()){reset();return null;}
        if(response!=null){
            if(pending){queued=response;return null;}
            pending=true;return response;
        }
        checkReady();return null;
    }
    byte[] written(boolean ok){
        if(!started||!pending)return null;
        pending=false;
        if(!ok){reset();return null;}
        if(queued!=null){byte[] next=queued;queued=null;pending=true;return next;}
        checkReady();return null;
    }
    private void checkReady(){
        ready=started&&!pending&&queued==null&&handshake.state()==HandshakeSession.State.VERIFIED;
    }
    String data(byte[] frame,String mac)throws Exception{
        if(!ready)return null;
        byte[] plain=A7Codec.decode(frame,mac,A7Codec::local);
        session.accept(plain);
        return session.takeCompleted();
    }
}
