public class Pigeon extends Bird implements Flyable,Danceable{
    private Flyer flyer;
    public Pigeon(String name, int age, String color) {
        super(name, age, color);
        this.flyer = new HighFlyingBird();
    }

    @Override
    public void fly(){
        System.out.println("Pigeon is flying");
    }
    @Override
    public void dance(){
        System.out.println("Pigeon is Dancing");
    }

}
