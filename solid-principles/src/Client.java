public class Client {

    static void makeBirdFly(Flyable B){
//        if(B instanceof Penguin){
//            System.out.println("Sorry penguins not supported");
//            return;
//        }
        System.out.println("Bird is flying");
        B.fly();
    }
    public static void main(String[] args) {
        Dove dove = new Dove("Dove",10,"white");
//        makeBirdFly(dove);
//
//        Pigeon pigeon = new Pigeon("Pigeon",13,"Black");
//        makeBirdFly(pigeon);
//
//        Penguin penguin = new Penguin("Penguin",15,"Blue");
//        //makeBirdFly(penguin);

    dove.fly();
    }

}
