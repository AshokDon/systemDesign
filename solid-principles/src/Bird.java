public abstract class Bird {
    private String name;
    private int age;
    private String color;
    //private String type;

    public Bird(String name, int age, String color) {
        this.name = name;
        this.age = age;
        this.color = color;

    }

//    public void fly(){
//        if(type.equalsIgnoreCase("pigeon")){
//            System.out.println("Pigeon is flying");
//        }
//        else if(type.equalsIgnoreCase("dove")){
//            System.out.println("Dove is flying");
//        }
//        else if(type.equalsIgnoreCase("crow")){
//            System.out.println("Crow is flying");
//        }
    //
//
//    }

    //abstract void fly();

    void eat(){
        System.out.println("Eating");
    }
}
