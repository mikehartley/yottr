package uk.co.yottr.form;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.Errors;
import uk.co.yottr.model.*;
import uk.co.yottr.repository.UserRepository;
import uk.co.yottr.testconfig.UnitConfig;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static uk.co.yottr.builder.BoatBuilder.aBoat;
import static uk.co.yottr.builder.UserBuilder.aUser;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = {UnitConfig.class})
public class FormsTest {

    @Autowired
    private Validator validator;

    @Autowired
    private UserRepository mockUserRepository;

    @BeforeEach
    public void resetMocks() {
        reset(mockUserRepository);
    }

    private static SignupForm aSignupForm() {
        final SignupForm form = new SignupForm();
        form.setUsername("newcomer");
        form.setPassword("a-long-password");
        form.setTitle("Ms");
        form.setFirstName("New");
        form.setLastName("Comer");
        form.setEmail("new@example.test");
        form.setMobile("07700 900123");
        form.setCountry(Country.UK);
        form.setPostcode("PO1 1AA");
        form.setAboutMe("Keen.");
        form.setCrew(true);
        return form;
    }

    @Test
    public void aMemberWithListingsCantStopBeingAnOwner() {
        final User member = aUser().withBoat().build();
        final MyDetailsForm form = MyDetailsForm.from(member);
        form.setOwner(false);
        final Errors errors = new BeanPropertyBindingResult(form, "user");

        form.checkStillOwnerOfAnyListings(member, errors);

        assertEquals("Not while there are listings. Delete them first.", errors.getFieldError("owner").getDefaultMessage());
    }

    @Test
    public void aMemberWithoutListingsCanStopBeingAnOwner() {
        final User member = aUser().build();
        final MyDetailsForm form = MyDetailsForm.from(member);
        form.setOwner(false);
        final Errors errors = new BeanPropertyBindingResult(form, "user");

        form.checkStillOwnerOfAnyListings(member, errors);

        assertFalse(errors.hasErrors());
    }

    @Test
    public void aCompleteSignupFormIsValid() {
        assertEquals(Set.of(), validator.validate(aSignupForm()));
    }

    @Test
    public void signupRejectsAUsernameThatIsTaken() {
        when(mockUserRepository.existsByUsernameIgnoreCase("newcomer")).thenReturn(true);

        final Set<ConstraintViolation<SignupForm>> violations = validator.validate(aSignupForm());

        assertEquals(1, violations.size(), "should be one violation: " + violations);
        final ConstraintViolation<SignupForm> violation = violations.iterator().next();
        assertEquals("username", violation.getPropertyPath().toString());
        assertEquals("Username not available", violation.getMessage());
    }

    @Test
    public void signupRejectsAUKAddressWithoutAUKPostcode() {
        for (String postcode : new String[] { "", "not a postcode", "PO1", "12345" }) {
            final SignupForm form = aSignupForm();
            form.setPostcode(postcode);

            final Set<ConstraintViolation<SignupForm>> violations = validator.validate(form);

            assertEquals(1, violations.size(), postcode + " should be one violation: " + violations);
            final ConstraintViolation<SignupForm> violation = violations.iterator().next();
            assertEquals("postcode", violation.getPropertyPath().toString(), "reported on the postcode field");
            assertEquals("must be a UK postcode", violation.getMessage());
        }
    }

    @Test
    public void signupAcceptsUKPostcodesWrittenEitherWay() {
        for (String postcode : new String[] { "PO1 1AA", "po11aa", "W8 4QT", "EC1A 1BB", "M1 1AE", "DY8 1AA" }) {
            final SignupForm form = aSignupForm();
            form.setPostcode(postcode);

            assertEquals(Set.of(), validator.validate(form), postcode + " should be valid");
        }
    }

    @Test
    public void signupLeavesThePostcodeOptionalOutsideTheUK() {
        final SignupForm form = aSignupForm();
        form.setCountry(Country.OTHER);
        form.setPostcode("");

        assertEquals(Set.of(), validator.validate(form));
    }

    @Test
    public void signupRejectsAnEmailAddressThatIsNotOne() {
        final SignupForm form = aSignupForm();
        form.setEmail("new.example.test");

        final Set<ConstraintViolation<SignupForm>> violations = validator.validate(form);

        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("email", violations.iterator().next().getPropertyPath().toString());
    }

    @Test
    public void signupMakesANewUserWithOnlyTheFormsDetails() {
        final User user = aSignupForm().toUser();

        assertNull(user.getId(), "a new user has no id");
        assertEquals("newcomer", user.getUsername());
        assertEquals("a-long-password", user.getPassword());
        assertEquals("Ms", user.getTitle());
        assertEquals("New", user.getFirstName());
        assertEquals("Comer", user.getLastName());
        assertEquals("new@example.test", user.getEmail());
        assertEquals("07700 900123", user.getMobile());
        assertEquals(Country.UK, user.getCountry());
        assertEquals("PO1 1AA", user.getPostcode());
        assertEquals("Keen.", user.getAboutMe());
        assertTrue(user.getUserRoles().isEmpty(), "roles are the controller's to give");
        assertEquals(Integer.valueOf(2), user.getMaxListings(), "the default listing limit");
    }

    @Test
    public void myDetailsStartsWithTheUsersDetailsButNoPassword() {
        final User user = aUser().build();

        final MyDetailsForm form = MyDetailsForm.from(user);

        assertEquals(user.getFirstName(), form.getFirstName());
        assertEquals(user.getEmail(), form.getEmail());
        assertNull(form.getPassword());
        assertFalse(form.isChangingPassword());
    }

    @Test
    public void myDetailsTreatsABlankPasswordAsKeepingTheCurrentOne() {
        final MyDetailsForm form = MyDetailsForm.from(aUser().build());
        form.setPassword("");

        assertFalse(form.isChangingPassword());
        assertEquals(Set.of(), validator.validate(form), "a blank password is not an error");
    }

    @Test
    public void signUpRefusesACommonPassword() {
        final SignupForm form = aSignupForm();
        form.setPassword("Password1234");

        final Set<ConstraintViolation<SignupForm>> violations = validator.validate(form);
        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("password", violations.iterator().next().getPropertyPath().toString());
    }

    @Test
    public void myDetailsChecksTheLengthOfANewPassword() {
        final MyDetailsForm form = MyDetailsForm.from(aUser().build());
        form.setPassword("eleven-char");

        assertTrue(form.isChangingPassword());
        final Set<ConstraintViolation<MyDetailsForm>> violations = validator.validate(form);
        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("password", violations.iterator().next().getPropertyPath().toString());
    }

    @Test
    public void memberDetailsRoundTripsAUserAndTheirListingLimit() {
        final User user = aUser().withMaxListings(3).build();

        final MemberDetailsForm form = MemberDetailsForm.from(user);
        form.setLastName("Corrected");
        form.setMaxListings(5);
        form.applyTo(user);

        assertEquals("Corrected", user.getLastName());
        assertEquals(Integer.valueOf(5), user.getMaxListings());
        assertEquals(Set.of(), validator.validate(form));
    }

    @Test
    public void memberDetailsNeedsASensibleListingLimit() {
        final MemberDetailsForm form = MemberDetailsForm.from(aUser().build());

        for (Integer limit : new Integer[] {null, -1, 100}) {
            form.setMaxListings(limit);
            final Set<ConstraintViolation<MemberDetailsForm>> violations = validator.validate(form);
            assertEquals(1, violations.size(), limit + " should be one violation: " + violations);
            assertEquals("maxListings", violations.iterator().next().getPropertyPath().toString());
        }
    }

    @Test
    public void listingFormRoundTripsABoat() {
        final Boat boat = aBoat().withOwner(aUser().build()).build();
        boat.setDateRelevantTo(LocalDate.of(2027, 6, 14));

        final ListingForm form = ListingForm.from(boat);

        assertEquals(boat.getTitle(), form.getTitle());
        assertEquals(boat.getMakeAndModel(), form.getMakeAndModel());
        assertEquals(boat.getVesselType(), form.getVesselType());
        assertEquals(boat.getYearBuilt(), form.getYearBuilt());
        assertEquals(boat.getRoleRequired(), form.getRoleRequired());
        assertEquals(List.of(Frequency.FrequencyEnum.HOLIDAYS), form.getFrequency());
        assertEquals(FinancialArrangement.FinancialArrangementEnum.NO_CONTRIBUTION, form.getFinancialArrangement());
        assertEquals(boat.getMinimumRequiredLevelByRank(), form.getMinimumRequiredLevelByRank());
        assertEquals(LocalDate.of(2027, 6, 14), form.getDateRelevantTo());
        assertEquals(Set.of(), validator.validate(form), "a stored boat makes a valid form");
    }

    @Test
    public void listingFormRejectsAnUnknownLevel() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).build());
        form.setMinimumRequiredLevelByRank(150);

        final Set<ConstraintViolation<ListingForm>> violations = validator.validate(form);

        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("minimumRequiredLevelKnown", violations.iterator().next().getPropertyPath().toString());
    }

    @Test
    public void listingFormRoundTripsTheTermsOfATrip() {
        final Boat boat = aBoat().withOwner(aUser().build()).build();
        boat.setSmoking(Smoking.YES_OUTSIDE);
        boat.setTravelExpenses(TravelExpenses.NEGOTIABLE);
        boat.setNumberOfCrewWanted(3);
        boat.setWhenFrom(LocalDate.of(2027, 6, 14));
        boat.setWhenTo(LocalDate.of(2027, 6, 28));

        final ListingForm form = ListingForm.from(boat);
        final Boat copy = aBoat().withOwner(aUser().build()).build();
        form.copyTo(copy);

        assertEquals(Smoking.YES_OUTSIDE, copy.getSmoking());
        assertEquals(TravelExpenses.NEGOTIABLE, copy.getTravelExpenses());
        assertEquals(Integer.valueOf(3), copy.getNumberOfCrewWanted());
        assertEquals(LocalDate.of(2027, 6, 14), copy.getWhenFrom());
        assertEquals(LocalDate.of(2027, 6, 28), copy.getWhenTo());
        assertEquals(Set.of(), validator.validate(form));
    }

    @Test
    public void listingFormNeedsTheLevelOfACourse() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).build());
        form.setSailingPurpose(SailingPurpose.COURSE);

        final Set<ConstraintViolation<ListingForm>> violations = validator.validate(form);

        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("courseLevelGivenWhenNeeded", violations.iterator().next().getPropertyPath().toString());

        form.setCourseLevel(CourseLevel.DAY_SKIPPER);
        assertEquals(Set.of(), validator.validate(form), "with its level");

        final Boat boat = aBoat().withOwner(aUser().build()).build();
        form.copyTo(boat);
        assertEquals(CourseLevel.DAY_SKIPPER, boat.getCourseLevel());
    }

    @Test
    public void listingFormDropsACourseLevelWhenItIsNotACourse() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).build());
        form.setSailingPurpose(SailingPurpose.CRUISING);
        form.setCourseLevel(CourseLevel.DAY_SKIPPER);

        final Boat boat = aBoat().withOwner(aUser().build()).build();
        form.copyTo(boat);

        assertNull(boat.getCourseLevel(), "only a course has a level");
    }

    @Test
    public void listingFormNeedsTheMoneyUnlessThereIsNoCostToCrew() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).build());
        assertEquals(Set.of(), validator.validate(form), "no cost to crew needs no amount");

        form.setFinancialArrangement(FinancialArrangement.FinancialArrangementEnum.FOOD_ONLY);
        Set<ConstraintViolation<ListingForm>> violations = validator.validate(form);
        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("moneyGivenUnlessNoCost", violations.iterator().next().getPropertyPath().toString());

        form.setMoneyAmount(25);
        assertEquals(1, validator.validate(form).size(), "an amount without what it's for");

        form.setMoneyPeriod(MoneyPeriod.WEEK);
        assertEquals(Set.of(), validator.validate(form), "both");

        form.setMoneyAmount(0);
        violations = validator.validate(form);
        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("moneyAmount", violations.iterator().next().getPropertyPath().toString());
    }

    @Test
    public void listingFormDropsTheMoneyWhenThereIsNoCostToCrew() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).build());
        form.setMoneyAmount(25);
        form.setMoneyPeriod(MoneyPeriod.WEEK);

        final Boat boat = aBoat().withOwner(aUser().build()).build();
        form.copyTo(boat);
        assertNull(boat.getMoneyAmount());
        assertNull(boat.getMoneyPeriod());

        form.setFinancialArrangement(FinancialArrangement.FinancialArrangementEnum.PAID);
        form.copyTo(boat);
        assertEquals(Integer.valueOf(25), boat.getMoneyAmount());
        assertEquals(MoneyPeriod.WEEK, boat.getMoneyPeriod());
        assertEquals(form.getMoneyAmount(), ListingForm.from(boat).getMoneyAmount(), "and back to the form");
    }

    @Test
    public void listingFormNeedsToKnowWhatIsOfferedWhenCrewPayABusiness() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).build());
        form.setFinancialArrangement(FinancialArrangement.FinancialArrangementEnum.COMMERCIAL);
        form.setMoneyAmount(900);
        form.setMoneyPeriod(MoneyPeriod.WEEK);

        final Set<ConstraintViolation<ListingForm>> violations = validator.validate(form);
        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("commercialOfferingGivenWhenCommercial", violations.iterator().next().getPropertyPath().toString());

        form.setCommercialOffering(CommercialOffering.SKIPPERED_CHARTER);
        assertEquals(Set.of(), validator.validate(form));
        final Boat boat = aBoat().withOwner(aUser().build()).build();
        form.copyTo(boat);
        assertEquals(CommercialOffering.SKIPPERED_CHARTER, boat.getCommercialOffering());
        assertEquals(CommercialOffering.SKIPPERED_CHARTER, ListingForm.from(boat).getCommercialOffering(), "and back to the form");

        form.setFinancialArrangement(FinancialArrangement.FinancialArrangementEnum.PAID);
        form.copyTo(boat);
        assertNull(boat.getCommercialOffering(), "only when crew pay a business");
    }

    @Test
    public void tuitionNeedsItsLevelLikeACourse() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).build());
        form.setSailingPurpose(SailingPurpose.CRUISING);
        form.setFinancialArrangement(FinancialArrangement.FinancialArrangementEnum.COMMERCIAL);
        form.setMoneyAmount(650);
        form.setMoneyPeriod(MoneyPeriod.COURSE);
        form.setCommercialOffering(CommercialOffering.TUITION);

        final Set<ConstraintViolation<ListingForm>> violations = validator.validate(form);
        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("courseLevelGivenWhenNeeded", violations.iterator().next().getPropertyPath().toString());

        form.setCourseLevel(CourseLevel.COMP_CREW);
        assertEquals(Set.of(), validator.validate(form));
        final Boat boat = aBoat().withOwner(aUser().build()).build();
        form.copyTo(boat);
        assertEquals(CourseLevel.COMP_CREW, boat.getCourseLevel(), "kept for tuition, though the purpose isn't a course");
    }

    @Test
    public void listingFormNeedsWhereFrom() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).build());
        form.setFromRegion(null);

        final Set<ConstraintViolation<ListingForm>> violations = validator.validate(form);

        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("fromRegion", violations.iterator().next().getPropertyPath().toString());
    }

    @Test
    public void listingFormNeedsWhereToForATripOrADelivery() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).to(null, null).build());
        form.setSailingPurpose(SailingPurpose.DELIVERY);

        Set<ConstraintViolation<ListingForm>> violations = validator.validate(form);
        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("whereToGivenWhenNeeded", violations.iterator().next().getPropertyPath().toString());

        form.setSailingPurpose(SailingPurpose.CRUISING);
        assertEquals(Set.of(), validator.validate(form), "cruising needn't go anywhere");

        form.setFrequency(List.of(Frequency.FrequencyEnum.WEEKENDS, Frequency.FrequencyEnum.TRIP));
        assertEquals(1, validator.validate(form).size(), "a trip goes somewhere");

        form.setToRegion(SailingRegion.CHANNEL_ISLANDS);
        assertEquals(Set.of(), validator.validate(form));
    }

    @Test
    public void aPlaceToNeedsItsRegion() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).to(null, null).build());
        form.setSailingPurpose(SailingPurpose.CRUISING);
        form.setToPlace("St Peter Port");

        final Set<ConstraintViolation<ListingForm>> violations = validator.validate(form);

        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("whereToGivenWhenNeeded", violations.iterator().next().getPropertyPath().toString());
    }

    @Test
    public void listingFormRoundTripsWhereFromAndTo() {
        final Boat boat = aBoat().withOwner(aUser().build())
                .from(SailingRegion.WEST_SCOTLAND, "Oban").to(SailingRegion.IRELAND, "Bangor").build();

        final ListingForm form = ListingForm.from(boat);
        assertEquals(Set.of(), validator.validate(form));
        final Boat copy = aBoat().withOwner(aUser().build()).build();
        form.copyTo(copy);

        assertEquals(SailingRegion.WEST_SCOTLAND, copy.getFromRegion());
        assertEquals("Oban", copy.getFromPlace());
        assertEquals(SailingRegion.IRELAND, copy.getToRegion());
        assertEquals("Bangor", copy.getToPlace());

        form.setFromPlace("  ");
        form.setToPlace(" Belfast ");
        form.copyTo(copy);
        assertNull(copy.getFromPlace(), "a blank place is none");
        assertEquals("Belfast", copy.getToPlace(), "trimmed");
    }

    @Test
    public void listingFormLimitsTheLengthOfAPlace() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).build());
        form.setFromPlace("x".repeat(61));

        final Set<ConstraintViolation<ListingForm>> violations = validator.validate(form);

        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("fromPlace", violations.iterator().next().getPropertyPath().toString());
    }

    @Test
    public void listingFormRefusesOffensiveWordsAndSaysWhich() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).build());
        form.setDescription("No wankers.");

        final Set<ConstraintViolation<ListingForm>> violations = validator.validate(form);

        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("description", violations.iterator().next().getPropertyPath().toString());
        assertEquals("has a word that isn't allowed here: \"wank\"", violations.iterator().next().getMessage());
    }

    @Test
    public void aMemberIsCrewOrAnOwnerOrBoth() {
        final SignupForm form = aSignupForm();
        form.setCrew(false);

        final Set<ConstraintViolation<SignupForm>> violations = validator.validate(form);
        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("crewOrOwner", violations.iterator().next().getPropertyPath().toString());

        form.setOwner(true);
        assertEquals(Set.of(), validator.validate(form), "an owner");
        form.setCrew(true);
        assertEquals(Set.of(), validator.validate(form), "both");

        final User user = form.toUser();
        assertTrue(user.isCrew());
        assertTrue(user.isOwner());
    }

    @Test
    public void signupRefusesAnOffensiveUsername() {
        final SignupForm form = aSignupForm();
        form.setUsername("big_tosser");

        final Set<ConstraintViolation<SignupForm>> violations = validator.validate(form);

        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("username", violations.iterator().next().getPropertyPath().toString());
    }

    @Test
    public void listingFormRefusesAStartAfterTheEnd() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).build());
        form.setWhenFrom(LocalDate.of(2027, 6, 28));
        form.setWhenTo(LocalDate.of(2027, 6, 14));

        final Set<ConstraintViolation<ListingForm>> violations = validator.validate(form);

        assertEquals(1, violations.size(), "should be one violation: " + violations);
        assertEquals("whenFromNotAfterWhenTo", violations.iterator().next().getPropertyPath().toString());
    }

    @Test
    public void listingFormAllowsADaySailAndOpenEndedDates() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).build());

        form.setWhenFrom(LocalDate.of(2027, 6, 14));
        form.setWhenTo(LocalDate.of(2027, 6, 14));
        assertEquals(Set.of(), validator.validate(form), "a day sail");

        form.setWhenTo(null);
        assertEquals(Set.of(), validator.validate(form), "no end date");

        form.setWhenFrom(null);
        form.setWhenTo(LocalDate.of(2027, 6, 14));
        assertEquals(Set.of(), validator.validate(form), "no start date");
    }

    @Test
    public void listingFormLimitsTheCrewWanted() {
        final ListingForm form = ListingForm.from(aBoat().withOwner(aUser().build()).build());

        form.setNumberOfCrewWanted(0);
        assertEquals(1, validator.validate(form).size(), "none");

        form.setNumberOfCrewWanted(100);
        assertEquals(1, validator.validate(form).size(), "too many");
    }
}
