package uk.co.yottr.form;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.validation.Errors;
import uk.co.yottr.model.Country;
import uk.co.yottr.model.User;
import uk.co.yottr.validator.Inoffensive;
import uk.co.yottr.validator.PhoneNumber;
import uk.co.yottr.validator.PostcodeMatchesCountry;

/**
 * The details a member can enter about themselves, on sign-up and on My Details.
 * <p>
 * The forms bind to these classes rather than to {@link User}, so a request can only set the fields that are
 * on the form: never the id, roles, listing limit or whether the account is enabled.
 */
@PostcodeMatchesCountry
public abstract class PersonalDetailsForm {

    static final String REQUIRED_ERROR_MSG = "required";

    @Size(max = 10)
    private String title;

    @NotNull(message = REQUIRED_ERROR_MSG)
    @Size(min = 1, max = 50)
    @Inoffensive
    private String firstName;

    @NotNull(message = REQUIRED_ERROR_MSG)
    @Size(min = 1, max = 50)
    @Inoffensive
    private String lastName;

    @NotBlank(message = REQUIRED_ERROR_MSG)
    @Email(message = "invalid email")
    private String email;

    @NotNull(message = REQUIRED_ERROR_MSG)
    @PhoneNumber
    private String mobile;

    @NotNull
    private Country country;

    // checked against the country by @PostcodeMatchesCountry
    @NotNull
    private String postcode;

    // what they're on Yottr as: at least one (isCrewOrOwner), and owner while they have listings
    private boolean crew;

    private boolean owner;

    @Size(max = 400)
    @Inoffensive
    private String aboutMe;

    void copyFrom(User user) {
        title = user.getTitle();
        firstName = user.getFirstName();
        lastName = user.getLastName();
        email = user.getEmail();
        mobile = user.getMobile();
        country = user.getCountry();
        postcode = user.getPostcode();
        aboutMe = user.getAboutMe();
        crew = user.isCrew();
        owner = user.isOwner();
    }

    void copyTo(User user) {
        user.setTitle(title);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(email);
        user.setMobile(mobile);
        user.setCountry(country);
        user.setPostcode(postcode);
        user.setAboutMe(aboutMe);
        user.setCrew(crew);
        user.setOwner(owner);
    }

    @AssertTrue(message = "Tick at least one.")
    public boolean isCrewOrOwner() {
        return crew || owner;
    }

    /**
     * Refuses unticking owner while the member has listings, which they'd then have no way to manage. It needs the
     * member, so the controllers call it alongside the annotated checks.
     */
    public void checkStillOwnerOfAnyListings(User member, Errors errors) {
        if (!owner && !member.getBoatListings().isEmpty()) {
            errors.rejectValue("owner", "owner.hasListings", "Not while there are listings. Delete them first.");
        }
    }

    public boolean isCrew() {
        return crew;
    }

    public void setCrew(boolean crew) {
        this.crew = crew;
    }

    public boolean isOwner() {
        return owner;
    }

    public void setOwner(boolean owner) {
        this.owner = owner;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }

    public Country getCountry() {
        return country;
    }

    public void setCountry(Country country) {
        this.country = country;
    }

    public String getPostcode() {
        return postcode;
    }

    public void setPostcode(String postcode) {
        this.postcode = postcode;
    }

    public String getAboutMe() {
        return aboutMe;
    }

    public void setAboutMe(String aboutMe) {
        this.aboutMe = aboutMe;
    }
}
