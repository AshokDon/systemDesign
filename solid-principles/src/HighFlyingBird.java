public class HighFlyingBird implements Flyer {

    public void highFly(){
        System.out.println("this bird flies high");
    }

    @Override
    public void flyAltitude() {
        highFly();
    }
}
