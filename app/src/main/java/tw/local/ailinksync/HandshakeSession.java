package tw.local.ailinksync;
import java.security.SecureRandom;
import java.util.Arrays;
final class HandshakeSession {
 interface Transform {byte[] apply(byte[] input);}
 enum State {IDLE,WAIT_CHALLENGE,WAIT_CONFIRM,VERIFIED,FAILED}
 private State state=State.IDLE;private byte[] challenge;private final Transform crypto;
 HandshakeSession(Transform crypto){this.crypto=crypto;}
 State state(){return state;}
 byte[] start(){byte[] random=new byte[16];new SecureRandom().nextBytes(random);return start(random);}
 byte[] start(byte[] random){if(random.length!=16)throw new IllegalArgumentException("challenge");challenge=random.clone();state=State.WAIT_CHALLENGE;return A6Frame.handshake(35,challenge);}
 byte[] receive(byte[] frame){if(state!=State.WAIT_CHALLENGE&&state!=State.WAIT_CONFIRM)return null;try{byte[] data=A6Frame.handshakeData(frame);int cmd=frame[2]&255;if(state==State.WAIT_CHALLENGE&&cmd==35){byte[] reply=crypto.apply(data.clone());if(reply==null||reply.length!=16)throw new IllegalStateException("crypto");state=State.WAIT_CONFIRM;return A6Frame.handshake(36,reply);}if(state==State.WAIT_CONFIRM&&cmd==36){byte[] expected=crypto.apply(challenge.clone());state=Arrays.equals(expected,data)?State.VERIFIED:State.FAILED;challenge=null;return null;}throw new IllegalArgumentException("unexpected command");}catch(RuntimeException e){fail();throw e;}}
 void fail(){state=State.FAILED;challenge=null;}
}
