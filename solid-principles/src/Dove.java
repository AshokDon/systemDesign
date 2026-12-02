public class Dove extends Bird implements Flyable{
    //private LowFlyingBird lowFlyingBird;
    private Flyer flyer;
    public Dove(String name, int age, String color) {
        super(name, age, color);
        this.flyer = new HighFlyingBird();
    }

    @Override
    public void fly(){
        flyer.flyAltitude();
        System.out.println("Dove is flying");
    }

}
